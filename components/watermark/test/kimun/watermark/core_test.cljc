(ns kimun.watermark.core-test
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.test-util.interface :as ktu]
            [kimun.host.interface :as host]
            [kimun.watermark.interface :as watermark]
            [kimun.watermark.core :as core]))

(def ^:private wm
  {:schema-version core/schema-version :parser-version "p" :decl-fp "d"
   :files {"a" "1" "b" "2"}})

(deftest schema-version-keeps-stored-watermarks-valid-test
  (is (= "3" core/schema-version)))

(deftest diff-modes-test
  (is (= :noop (:mode (watermark/diff wm wm))))
  (is (= :rebuild (:mode (watermark/diff nil wm))))
  (is (= :rebuild (:mode (watermark/diff wm (assoc wm :decl-fp "e")))))
  (is (= {:mode :incremental-files :changed-files #{"a"} :deleted-files #{"b"}}
         (watermark/diff wm (assoc wm :files {"a" "9"})))))

(deftest prov-activity-is-content-addressed-test
  (let [m {:at "2026-01-01T00:00:00Z" :retract-sources ["b" "a"]}
        act (watermark/prov-activity host/host m)]
    (is (= "kimun" (:actor act)))
    (is (= ["a" "b"] (:retract-sources act)))
    (is (= act (watermark/prov-activity host/host m)))))

(deftest a-sync-says-the-commit-it-saw
  ;; a watermark kept up to date file by file said for ever the commit of the first build,
  ;; so every publication after the first named a commit it had not seen (2026-12-28)
  (let [root (str (ktu/temp-dir "kimun-watermark-"))
        git! (fn [& args]
               (let [p (-> (ProcessBuilder. ^java.util.List (into ["git" "-c" "user.name=t" "-c" "user.email=t@e"] args))
                           (.directory (java.io.File. root))
                           (.redirectErrorStream true)
                           .start)
                     out (slurp (.getInputStream p))]
                 (is (zero? (.waitFor p)) out)
                 (str/trim out)))]
    (try
      (git! "init" "-q")
      (spit (str (fs/path root "a.md")) "one\n")
      (git! "add" "a.md")
      (git! "commit" "-qm" "one")
      (let [first-head (git! "rev-parse" "HEAD")
            built (watermark/compute host/host root [] ["a.md"])]
        (is (= first-head (:head built)))
        (spit (str (fs/path root "a.md")) "two\n")
        (git! "commit" "-qam" "two")
        (let [synced (watermark/observe host/host root built ["a.md"] [])]
          (is (= (git! "rev-parse" "HEAD") (:head synced)))
          (is (not= first-head (:head synced)))
          (is (not= (:files built) (:files synced)))))
      (finally (fs/delete-tree root)))))

(deftest a-file-that-did-not-change-does-not-look-changed-test
  ;; a sync says the entry of a file it read as the hash of its text and a build says the
  ;; one of a committed file as its git blob: after a commit every command read the file
  ;; again and published, for ever (2026-12-28)
  (let [root (str (ktu/temp-dir "kimun-watermark-"))
        git! (fn [& args]
               (let [p (-> (ProcessBuilder. ^java.util.List (into ["git" "-c" "user.name=t" "-c" "user.email=t@e"] args))
                           (.directory (java.io.File. root))
                           (.redirectErrorStream true)
                           .start)
                     out (slurp (.getInputStream p))]
                 (is (zero? (.waitFor p)) out)
                 (str/trim out)))
        write! #(spit (str (fs/path root %1)) %2)
        build (fn [known] (watermark/compute host/host root [] ["a.md" "b.md"] (:files known)))
        mode #(:mode (watermark/diff %1 %2))]
    (try
      (git! "init" "-q")
      (write! "a.md" "one\n")
      (write! "b.md" "same\n")
      (git! "add" "a.md" "b.md")
      (git! "commit" "-qm" "one")
      (let [built (build nil)]
        (write! "a.md" "two\n")
        (git! "commit" "-qam" "two")
        (let [synced (watermark/observe host/host root built ["a.md"] [])]
          (is (str/starts-with? (get-in synced [:files "a.md"]) "sha256:") "said as the hash of what was read")
          (is (not= (:files synced) (:files (build nil))) "and git says it as its blob")
          (testing "committed after it was read"
            (is (= (:files synced) (:files (build synced))))
            (is (= :noop (mode synced (build synced)))))
          (testing "one that did change is still seen, and only that one"
            (write! "b.md" "other\n")
            (is (= {:mode :incremental-files :changed-files #{"b.md"} :deleted-files #{}}
                   (select-keys (watermark/diff synced (build synced)) [:mode :changed-files :deleted-files])))
            (write! "a.md" "three\n")
            (is (= #{"a.md" "b.md"} (:changed-files (watermark/diff synced (build synced)))))
            (git! "checkout" "-q" "--" "a.md" "b.md"))
          (testing "read while it was not committed, and committed since"
            (write! "b.md" "dirty\n")
            (let [dirty (build synced)]
              (is (str/starts-with? (get-in dirty [:files "b.md"]) "sha256:"))
              (git! "commit" "-qam" "three")
              (is (= :noop (mode dirty (build dirty))))
              (is (not= (:files dirty) (:files (build nil)))))))
        (testing "without the entries kept it is the build it always was"
          (is (= (build nil) (watermark/compute host/host root [] ["a.md" "b.md"])))))
      (finally (fs/delete-tree root)))))
