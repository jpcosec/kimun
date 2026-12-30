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

(deftest stat-signature-walks-the-disk-without-git-test
  (let [root (str (ktu/temp-dir "kimun-statsig-"))
        ext (str (ktu/temp-dir "kimun-statsig-ext-"))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "readers.clj")) "(ns r)\n")
      (spit (str (fs/path root "kimun.include.edn")) (pr-str {:include/version 1 :models [] :documents [] :sources {"codigo" ext}}))
      (spit (str (fs/path root ".gitignore")) "ignored.md\n")
      (fs/create-dirs (fs/path root "docs"))
      (spit (str (fs/path root "docs" "a.md")) "a\n")
      (fs/create-dirs (fs/path ext "src"))
      (spit (str (fs/path ext "src" "a.clj")) "(ns a)\n")
      (fs/create-dirs (fs/path root ".kimun"))
      (spit (str (fs/path root ".kimun" "store.edn")) "x\n")
      (let [sig (watermark/stat-signature root)]
        (is (map? (:stats sig)) "a plain map of stats, compared by value")
        (is (set? (:ignored sig)) "the ignored set it was walked with")
        (is (contains? (:stats sig) "kimun/readers.clj"))
        (is (contains? (:stats sig) "kimun.include.edn"))
        (is (contains? (:stats sig) ".gitignore") "ignore rules are part of the signature")
        (is (contains? (:stats sig) "docs/a.md"))
        (is (contains? (:stats sig) "@codigo/src/a.clj") "the :sources folder under its @name")
        (is (not (contains? (:stats sig) ".kimun/store.edn")) "the store is not watched")
        (is (= sig (watermark/stat-signature root)) "stable while nothing changes")
        (spit (str (fs/path root "docs" "a.md")) "bb\n")
        (is (not= sig (watermark/stat-signature root))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(defn- git-in!
  "Runs `git args` in `dir`; fails the test when git fails."
  [dir & args]
  (let [p (-> (ProcessBuilder. ^java.util.List (into ["git" "-c" "user.name=t" "-c" "user.email=t@e"] args))
              (.directory (java.io.File. dir))
              (.redirectErrorStream true)
              .start)
        out (slurp (.getInputStream p))]
    (is (zero? (.waitFor p)) (str "git " (str/join " " args) ": " out))))

(deftest stat-signature-watches-the-files-of-each-lock-entry-test
  (let [root (str (ktu/temp-dir "kimun-sig-lock-"))
        pkg (str (ktu/temp-dir "kimun-sig-pkg-"))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "readers.clj")) "(ns r)\n")
      (spit (str (fs/path root "kimun.lock.edn")) "[]\n")
      (fs/create-dirs (fs/path pkg "src"))
      (spit (str (fs/path pkg "pkg.edn")) "{:id ext/view}\n")
      (spit (str (fs/path pkg "src" "view.clj")) "(ns ext.view)\n")
      (let [locks [{:rel "locked:ext/view/pkg.edn" :abs (str (fs/path pkg "pkg.edn"))}
                   {:rel "locked:ext/view/src/view.clj" :abs (str (fs/path pkg "src" "view.clj"))}]
            sig (watermark/stat-signature root locks #{})]
        (is (contains? (:stats sig) "kimun.lock.edn") "the lock file itself")
        (is (contains? (:stats sig) "locked:ext/view/pkg.edn") "the pkg.edn of an entry outside the root")
        (is (contains? (:stats sig) "locked:ext/view/src/view.clj") "its .clj entry, outside the root")
        (is (= sig (watermark/stat-signature root locks #{})) "stable while nothing changes")
        (spit (str (fs/path pkg "src" "view.clj")) "(ns ext.view) ; editado\n")
        (is (not= sig (watermark/stat-signature root locks #{})) "an edit of the outside entry changes it")
        (spit (str (fs/path pkg "pkg.edn")) "{:id ext/view :version \"0.2.0\"}\n")
        (is (not= sig (watermark/stat-signature root locks #{})) "an edit of the outside pkg.edn changes it"))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree pkg)))))

(deftest stat-signature-skips-what-git-ignores-unless-generated-test
  (let [root (str (ktu/temp-dir "kimun-sig-ign-"))
        ext (str (ktu/temp-dir "kimun-sig-ign-ext-"))]
    (try
      ;; project: runs/ named by a rule, tmp/* (not closed), cache/ self-closing, gen/ ignored but :generated
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "readers.clj")) "(ns r)\n")
      (spit (str (fs/path root "kimun.include.edn"))
            (pr-str {:include/version 1 :models [] :documents []
                     :generated ["gen/**"] :sources {"codigo" ext}}))
      (spit (str (fs/path root ".gitignore")) "runs/\ntmp/*\ngen/\n")
      (doseq [rel ["runs/records/a.edn" "tmp/x.txt" "cache/data.bin" "gen/g.md" "docs/a.md"]]
        (let [f (fs/path root rel)] (fs/create-dirs (fs/parent f)) (spit (str f) "x\n")))
      (spit (str (fs/path root "cache" ".gitignore")) "*\n")
      ;; the :sources folder is a git repository of its own, ignoring secret/
      (fs/create-dirs (fs/path ext "src"))
      (spit (str (fs/path ext "src" "a.clj")) "(ns a)\n")
      (spit (str (fs/path ext ".gitignore")) "secret/\n")
      (fs/create-dirs (fs/path ext "secret"))
      (spit (str (fs/path ext "secret" "s.txt")) "s\n")
      (git-in! root "init" "-q")
      (git-in! ext "init" "-q")
      (let [skip (watermark/ignored-skip-set root)
            sig (watermark/stat-signature root nil skip)]
        (is (contains? skip "runs") "closed: named by a rule")
        (is (contains? skip "cache") "closed: its own ignore file ignores it whole")
        (is (contains? skip "tmp/x.txt") "an ignored file git lists on its own")
        (is (not (contains? skip "tmp")) "tmp is not closed: only its contents are ignored")
        (is (not (contains? skip "gen")) ":generated paths are not skipped")
        (is (contains? skip "@codigo/secret") "a :sources folder that is a git repo, under its @name")
        (is (not (contains? (:stats sig) "runs/records/a.edn")) "a closed dir is not entered")
        (is (not (contains? (:stats sig) "cache/data.bin")))
        (is (contains? (:stats sig) "cache/.gitignore") "the rule that closes it is still watched")
        (is (not (contains? (:stats sig) "tmp/x.txt")) "an ignored file git lists on its own is not in the signature")
        (is (not (contains? skip "tmp")) "but tmp is not skipped as a dir: a new file there is walked and seen")
        (is (contains? (:stats sig) "gen/g.md") "a :generated file is watched")
        (is (contains? (:stats sig) "@codigo/src/a.clj"))
        (is (not (contains? (:stats sig) "@codigo/secret/s.txt")))
        (is (contains? (:stats sig) ".gitignore") "the rules of the project are watched")
        (is (= skip (:ignored sig)) "the signature keeps the ignored set it was walked with")
        (is (= sig (watermark/stat-signature root nil skip)) "stable while nothing changes")
        (spit (str (fs/path root "cache" ".gitignore")) "\n")
        (is (not= sig (watermark/stat-signature root nil skip)) "a change of the rule of a closed dir is seen"))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest stat-signature-sees-a-same-millisecond-same-length-edit-test
  ;; two writes in the same millisecond with the same length: ctime tells them apart on Linux
  (let [root (str (ktu/temp-dir "kimun-statsig-ctime-"))
        f (fs/path root "a.txt")]
    (try
      (fs/create-dirs root)
      (spit (str f) "aaaa")
      (let [t (java.nio.file.attribute.FileTime/fromMillis 1700000000000)]
        (java.nio.file.Files/setLastModifiedTime f t)
        (let [before (watermark/stat-signature root)]
          (spit (str f) "bbbb")
          (java.nio.file.Files/setLastModifiedTime f t)
          (let [after (watermark/stat-signature root)
                [m1 s1 c1] (get-in before [:stats "a.txt"])
                [m2 s2 c2] (get-in after [:stats "a.txt"])] 
            (is (= m1 m2) "same millisecond")
            (is (= s1 s2) "same length")
            (is (not= c1 c2) "ctime moved with the write")
            (is (not= before after)))))
      (finally (fs/delete-tree root)))))
