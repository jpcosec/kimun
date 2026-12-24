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
