(ns kimun.project-files.files-test
  "The confined write of a project file."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.project-files.files :as files]
            [kimun.test-util.interface :as ktu]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest write-project-file-stays-inside-the-project
  (let [root (str (ktu/temp-dir "kimun-write-"))]
    (is (= "docs/out.md" (files/write-project-file! root "docs/out.md" "# Out\n")))
    (is (= "# Out\n" (slurp (str (fs/path root "docs" "out.md")))))
    (is (= :path/forbidden (err-type #(files/write-project-file! root "../x.md" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! root "/tmp/x.md" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! root ".git/x" "x"))))
    (fs/create-dirs (fs/path root "docs" "dir"))
    (is (= :path/not-a-file (err-type #(files/write-project-file! root "docs/dir" "x"))))))

(deftest write-project-file-creates-directories-and-refuses-escapes
  (let [dir (ktu/temp-dir "kimun-ops-write-")]
    (is (= "docs/out/n.md" (files/write-project-file! dir "docs/out/n.md" "# N\n")))
    (is (= "# N\n" (slurp (str (fs/path dir "docs/out/n.md")))) "creates the directories it needs")
    (is (= :path/forbidden (err-type #(files/write-project-file! dir "../escape.md" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! dir "/etc/passwd" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! dir ".kimun/seen.edn" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! dir ".git/x" "x"))))
    (is (= :path/not-a-file (err-type #(files/write-project-file! dir "docs" "x")))
        "a directory is reported as such, not as an unexpected failure")))

(defn- src-project
  "A project `root` declaring `:sources {\"codigo\" <ext>}` with `ext/src/x.clj` in it."
  []
  (let [root (str (ktu/temp-dir "kimun-srcfiles-proj-"))
        ext (str (ktu/temp-dir "kimun-srcfiles-ext-"))]
    (spit (str (fs/path root "kimun.include.edn"))
          (pr-str {:include/version 1 :models [] :documents [] :sources {"codigo" ext}}))
    (fs/create-dirs (fs/path ext "src"))
    (spit (str (fs/path ext "src" "x.clj")) "(defn f \"hace algo\" [])\n")
    (spit (str (fs/path root "README.md")) "# Proyecto\n")
    [root ext]))

(deftest repo-file-list-includes-the-declared-source-by-name
  (let [[root _ext] (src-project)]
    (is (contains? (set (files/repo-file-list root)) "@codigo/src/x.clj"))
    (is (contains? (set (files/repo-file-list root)) "README.md"))))

(deftest project-reader-reads-a-declared-source-and-nothing-else-outside
  (let [[root ext] (src-project)]
    (is (= "(defn f \"hace algo\" [])\n" ((files/project-reader root) "@codigo/src/x.clj")))
    (is (nil? ((files/project-reader root) "@codigo/src/missing.clj")))
    (is (nil? ((files/project-reader root) "@codigo/../kimun.include.edn")))
    (is (nil? ((files/project-reader root) (str "@codigo/" (fs/file-name ext) "/x.clj"))))
    (is (= "# Proyecto\n" ((files/project-reader root) "README.md")))))

(deftest writes-by-source-name-are-rejected
  (let [[root _ext] (src-project)]
    (is (= :path/forbidden (err-type #(files/write-project-file! root "@codigo/src/x.clj" "x"))))
    (is (= :path/forbidden (err-type #(files/write-project-file! root "@codigo/src/nuevo.clj" "x"))))
    (is (not (fs/exists? (fs/path root "@codigo")))) "nothing was created inside the project"))

(deftest an-undeclared-at-name-is-an-ordinary-project-path
  (let [[root _ext] (src-project)]
    ;; the project really has a folder called `@algo`, and no source declares "algo"
    (fs/create-dirs (fs/path root "@algo"))
    (spit (str (fs/path root "@algo" "propio.md")) "# propio\n")
    (is (contains? (set (files/repo-file-list root)) "@algo/propio.md"))
    (is (= "# propio\n" ((files/project-reader root) "@algo/propio.md")))
    (is (= "@algo/nuevo.md" (files/write-project-file! root "@algo/nuevo.md" "nuevo\n"))
        "writable: the name is a source only when declared")
    (is (files/readable-file? root "@algo/propio.md"))))
