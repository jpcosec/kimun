(ns kimun.pkg.locked-plugins-test
  "External plugin packages mounted by `kimun.lock.edn` with relative paths, loaded in a live
   session (docs/v2/12 owner 2026-12-12: kimun's logic and ring separation, outside the sldb
   repository). The packages are in-repo fixtures shaped like a real
   `kimun-plugin-deskops` package: `fakeonto` (Ring 1, `test/fixtures/plugins/fakeonto`) and
   `fakereaders` (Ring 3 over it, `test/fixtures/plugins/fakereaders`).

   The host project is a temp directory outside the repository, so the lock paths escape its
   root with `../`, which is the case a later task needs when mounting a real sibling repo."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.pkg.resolver :as resolver]
            [kimun.test-util.interface :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- plugin-dir [name] (str (fs/path repo "test" "fixtures" "plugins" name)))

(defn- rel-to
  "`dir` as a lock `:path` relative to `root`: `../`-escaping, forward slashes."
  [root dir]
  (str/replace (str (fs/normalize (fs/relativize (fs/path root) (fs/path dir)))) "\\" "/"))

(defn- host!
  "A host project pinning both fixture packages by relative path, with one Markdown note the
   Ring 3 reader is meant to read."
  []
  (let [root (str (ktu/temp-dir "kimun-locked-session-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "notes"))
    (spit (str (fs/path root "kimun.lock.edn"))
          (pr-str [{:id 'fake/onto :path (rel-to root (plugin-dir "fakeonto"))}
                   {:id 'fake/readers :path (rel-to root (plugin-dir "fakereaders"))}]))
    (spit (str (fs/path root "kimun" "app.clj")) "(ns app)\n")
    (spit (str (fs/path root "notes" "hello.md"))
          "---\nstatus: open\n---\n\n# Hello note\n\nBody.\n")
    root))

(defn- run [root & argv]
  (:envelope (command/run (vec argv) {} (str root) test-sdk/base)))

(deftest the-lock-pins-external-packages-by-a-relative-path
  (let [root (host!)
        res (resolver/check-project root)]
    (is (true? (:ok res)) (pr-str (:findings res)))
    (is (= 2 (get-in res [:by-origin :locked])) "both packages come from kimun.lock.edn")
    (is (str/starts-with? (rel-to root (plugin-dir "fakeonto")) "..")
        "the pin escapes the host root, as a sibling repository would")))

(deftest the-ring-3-reader-of-a-locked-package-runs-in-session
  (let [root (host!)
        e (run root "declare" "read")]
    (is (true? (:ok e)) (pr-str (:error e)))
    (testing "the locked Ring 3 package was loaded and its (reading ...) matched the note"
      (let [readings (get-in e [:data :readings])]
        (is (= 1 (count readings)) (pr-str readings))
        (is (= "notes/**/*.md" (:pattern (first readings))))
        (is (= "locked:fake/readers/src/fake/readers.clj" (get-in (first readings) [:at :file]))
            "the reader came from the locked external entry, not from the host project")
        (is (= 1 (:matched (first readings))))
        (is (= 0 (:errors (first readings))))
        (is (= 2 (:propositions (first readings)))
            "the note got a type and a title; its frontmatter status is the third fact")))
    (testing "the summary counts it as a reading that produced propositions"
      (is (= 2 (get-in e [:data :summary :read-propositions])))
      (is (= 0 (get-in e [:data :summary :reading-errors]))))
    (testing "the facts land in the graph the declarations see"
      (let [q (run root "declare" "read" "--proposition" "")]
        (is (true? (:ok q)) "the session still answers after the reading")))))

(deftest without-the-lock-nothing-external-loads
  (let [root (str (ktu/temp-dir "kimun-unlocked-session-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "notes"))
    (spit (str (fs/path root "kimun" "app.clj")) "(ns app)\n")
    (spit (str (fs/path root "notes" "hello.md")) "---\nstatus: open\n---\n\n# Hello note\n")
    (let [res (resolver/check-project root)
          e (run root "declare" "read")]
      (is (true? (:ok res)))
      (is (zero? (get-in res [:by-origin :locked])) "no lock, no locked package")
      (is (true? (:ok e)))
      (is (empty? (get-in e [:data :readings]))
          "the fixture reader is not on the classpath unless the lock mounts it"))))
