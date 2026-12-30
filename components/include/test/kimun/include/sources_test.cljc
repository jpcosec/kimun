(ns kimun.include.sources-test
  "The `:sources` of `kimun.include.edn` (docs/v2/13): a declared read-only folder outside
   the project, named `@name/…` for the file list, the readers and the anchors. One place —
   `kimun.include.core` — resolves the name to a real path."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.git.interface :as git]
            [kimun.include.core :as inc]
            [kimun.test-util.interface :as ktu]))

(defn- write! [root rel text]
  (let [f (fs/path root rel)]
    (fs/create-dirs (fs/parent f))
    (spit (str f) text)))

(defn- project-with-source
  "A project dir with a `kimun.include.edn` declaring `:sources {\"codigo\" <ext>}` and an
   external dir holding `src/x.clj`, `src/y.clj`, `.git/HEAD`, `ignorado.clj`; returns
   `[root ext]`."
  ([ext]
   (let [root (str (ktu/temp-dir "kimun-src-proj-"))
         ext (str ext)]
     (write! root "kimun.include.edn"
             (pr-str {:include/version 1 :models [] :documents []
                      :sources {"codigo" ext}}))
     (write! ext "src/x.clj" "(defn f \"hace algo\" [])\n")
     (write! ext "src/y.clj" "(defn g [] [])\n")
     (write! ext ".git/HEAD" "ref: refs/heads/main\n")
     (write! ext "ignorado.clj" "(defn h [] [])\n")
     [root ext])))

(deftest source-decls-and-info
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (is (= {"codigo" ext} (inc/source-decls root)))
    (is (= ["codigo"] (inc/source-names root)))
    (is (= {"codigo" {:exists? true :declared ext}} (inc/source-info root))))
  (let [root (str (ktu/temp-dir "kimun-src-proj-"))
        gone (str (fs/path (ktu/temp-dir "kimun-src-gone-") "no-existe"))]
    (write! root "kimun.include.edn"
            (pr-str {:include/version 1 :models [] :documents [] :sources {"codigo" gone}}))
    (is (= {"codigo" {:exists? false :declared gone}} (inc/source-info root)))
    (is (= [] (inc/source-files root)) "a declared but missing folder lists nothing")))

(deftest source-files-lists-the-folder-under-its-name
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (is (= ["@codigo/ignorado.clj" "@codigo/src/x.clj" "@codigo/src/y.clj"] (inc/source-files root)))
    (is (not (some #(str/includes? % ".git") (inc/source-files root))) "never .git")))

(deftest resolve-source-file-confines-to-the-folder
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (testing "a named file resolves to the real path"
      (is (= (str (fs/path ext "src/x.clj"))
             (str (:abs (inc/resolve-source-file root "@codigo/src/x.clj"))))
          (= "src/x.clj" (:rel (inc/resolve-source-file root "@codigo/src/x.clj")))))
    (testing "reads go through read-source-file"
      (is (= "(defn f \"hace algo\" [])\n" (inc/read-source-file root "@codigo/src/x.clj"))))
    (testing "nothing outside the folder resolves"
      (is (nil? (inc/resolve-source-file root "@codigo/../secrets.clj")))
      (is (nil? (inc/resolve-source-file root "@codigo/.git/HEAD")))
      (is (nil? (inc/resolve-source-file root "@codigo/src/missing.clj")))
      (is (nil? (inc/resolve-source-file root "@otro/src/x.clj")) "undeclared name"))
    (testing "a link that leaves the folder is not followed"
      (let [outside (ktu/temp-dir "kimun-src-outside-")]
        (write! outside "secret.clj" "(defn s [] [])\n")
        (fs/create-sym-link (fs/path ext "src/link.clj") (fs/path outside "secret.clj"))
        (is (nil? (inc/resolve-source-file root "@codigo/src/link.clj")))
        (is (not (some #{"@codigo/src/link.clj"} (inc/source-files root))))))))

(deftest a-link-into-the-git-of-the-folder-is-not-read
  (doseq [git? [false true]]
    (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
      (when git?
        (fs/delete-tree (fs/path ext ".git"))
        (is (zero? (:exit (git/run ext ["init" "-q"])))))
      (fs/create-sym-link (fs/path ext "src/head.clj") (fs/path ext ".git/HEAD"))
      (is (nil? (inc/resolve-source-file root "@codigo/src/head.clj")))
      (is (not (some #{"@codigo/src/head.clj"} (inc/source-files root)))))))

(deftest a-folder-that-appears-after-its-declaration-is-read
  (let [root (str (ktu/temp-dir "kimun-src-proj-"))
        ext (str (fs/path (ktu/temp-dir "kimun-src-later-") "luego"))]
    (write! root "kimun.include.edn"
            (pr-str {:include/version 1 :models [] :documents [] :sources {"codigo" ext}}))
    (is (= [] (inc/source-files root)))
    (write! ext "x.clj" "(def a 1)\n")
    (is (= ["@codigo/x.clj"] (inc/source-files root)))
    (is (= "(def a 1)\n" (inc/read-source-file root "@codigo/x.clj")))))

(deftest a-git-source-respects-what-its-git-ignores
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (fs/write-lines (fs/path ext ".gitignore") ["ignorado.clj"])
    ;; make the folder a git work tree so its ignore rules count
    (let [{:keys [exit]} (git/run ext ["init" "-q"])]
      (is (zero? exit)))
    (is (= ["@codigo/.gitignore" "@codigo/src/x.clj" "@codigo/src/y.clj"] (inc/source-files root))
        "ignorado.clj is out; .git is never read")))

(deftest a-circular-directory-link-does-not-hang-the-walk
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (fs/create-dirs (fs/path ext "sub"))
    (spit (str (fs/path ext "sub" "ok.clj")) "(defn ok [] [])\n")
    ;; sub/loop -> .. : a linked directory, never followed
    (fs/create-sym-link (fs/path ext "sub" "loop") (fs/path ext))
    (is (= ["@codigo/ignorado.clj" "@codigo/src/x.clj" "@codigo/src/y.clj" "@codigo/sub/ok.clj"]
           (inc/source-files root))
        "terminates and never enters the linked dir")))

(deftest a-declared-name-colliding-with-a-project-dir-is-an-error
  (let [[root ext] (project-with-source (ktu/temp-dir "kimun-src-ext-"))]
    (fs/create-dirs (fs/path root "@codigo"))
    (spit (str (fs/path root "@codigo" "propio.md")) "# del proyecto\n")
    (is (= :include/invalid
           (try (inc/source-files root) nil
                (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))
        "reading the declaration with the collision fails clearly")))
