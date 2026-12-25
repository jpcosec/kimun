(ns kimun.versioned-write.write-tx-test
  "Tests for Point 9: transactional multi-file write with cooperative JVM + OS
   file locking, zero-disk-write validation phase, exact byte rollback on
   mid-apply/after-commit failures, and `prov:Activity` logging via SDK."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.versioned-write.write :as write]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.project-files.interface.sdk :as project-files-sdk]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group project-files-sdk/group journal-sdk/group] []))

(deftest save-many-atomic-commit-and-validation-isolation
  (let [root (ktu/temp-dir "kimun-write-tx-")
        f1 (fs/path root "docs" "a.md")
        f2 (fs/path root "docs" "b.md")
        f3 (fs/path root "docs" "c.md")]
    (fs/create-dirs (fs/path root "docs"))
    (spit (str f1) "alpha-v1\n")
    (spit (str f2) "beta-v1\n")
    (spit (str f3) "gamma-v1\n")
    (let [h1 (write/file-hash f1)
          h2 (write/file-hash f2)]
      (testing "Validation/conflict failure on file #2 writes nothing to file #1"
        (is (thrown-with-msg?
             clojure.lang.ExceptionInfo #"file changed on disk"
             (authoring/save-documents!
              root
              [{:path "docs/a.md" :content "alpha-v2\n" :expected-hash h1}
               {:path "docs/b.md" :content "beta-v2\n" :expected-hash "wrong-hash"}]
              {})))
        (is (= "alpha-v1\n" (slurp (str f1))))
        (is (= "beta-v1\n" (slurp (str f2)))))

      (testing "Batch commit updates, creates, and deletes files together with hashes"
        (let [res (authoring/save-documents!
                   root
                   [{:path "docs/a.md" :content "alpha-v2\n" :expected-hash h1}
                    {:path "docs/b.md" :content "beta-v2\n" :expected-hash h2}
                    {:path "docs/new.md" :content "fresh\n"}
                    {:path "docs/c.md" :delete? true}]
                   {})]
          (is (true? (:ok res)))
          (is (= "alpha-v2\n" (slurp (str f1))))
          (is (= "beta-v2\n" (slurp (str f2))))
          (is (= "fresh\n" (slurp (str (fs/path root "docs" "new.md")))))
          (is (not (fs/exists? f3)))
          (is (= h1 (get-in res [:before-hashes "docs/a.md"])))
          (is (nil? (get-in res [:after-hashes "docs/c.md"]))))))))

(deftest save-many-rolls-back-on-mid-apply-or-after-commit-error
  (let [root (ktu/temp-dir "kimun-write-rb-")
        f1 (fs/path root "docs" "keep.md")
        f2 (fs/path root "docs" "remove-me.md")
        f3 (fs/path root "docs" "created.md")]
    (fs/create-dirs (fs/path root "docs"))
    (spit (str f1) "original-keep\r\n")
    (spit (str f2) "original-remove\n")
    (testing "Exception in `:after-commit` rolls back existing edits, deletions, and newly created files"
      (is (thrown-with-msg?
           clojure.lang.ExceptionInfo #"simulated engine commit failure"
           (authoring/save-documents!
            root
            [{:path "docs/keep.md" :content "mutated\n"}
             {:path "docs/remove-me.md" :delete? true}
             {:path "docs/created.md" :content "temp-created\n"}]
            {:after-commit (fn [_]
                             (throw (ex-info "simulated engine commit failure" {:type :test/abort})))})))
      (is (= "original-keep\r\n" (slurp (str f1))))
      (is (= "original-remove\n" (slurp (str f2))))
      (is (not (fs/exists? f3))))))

(deftest save-many-compares-the-expected-hash-under-the-lock
  (let [root (ktu/temp-dir "kimun-write-hash-")
        file (str (fs/path root "a.md"))
        _ (spit file "seen\n")
        seen (write/file-hash file)
        lock write/with-write-lock!]
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo #"file changed on disk"
         (with-redefs [write/with-write-lock! (fn [path opts f]
                                                (lock path opts (fn [] (spit file "theirs\n") (f))))]
           (authoring/save-documents! root [{:path "a.md" :content "mine\n" :expected-hash seen}] {}))))
    (is (= "theirs\n" (slurp file)))))

(deftest save-many-undoes-the-files-written-before-one-fails
  (let [root (ktu/temp-dir "kimun-write-mid-")
        a (str (fs/path root "a.md"))
        locked (fs/path root "locked")]
    (spit a "old\n")
    (fs/create-dirs locked)
    (fs/set-posix-file-permissions locked "r-xr-xr-x")
    (try
      (is (thrown? java.nio.file.AccessDeniedException
                   (authoring/save-documents! root [{:path "a.md" :content "new\n"}
                                                    {:path "locked/b.md" :content "b\n"}]
                                              {})))
      (is (= "old\n" (slurp a)))
      (finally (fs/set-posix-file-permissions locked "rwxr-xr-x")))))

(deftest the-write-lock-is-outside-the-tree-and-one-per-real-root
  (let [root (ktu/temp-dir "kimun-write-where-")
        other (ktu/temp-dir "kimun-write-link-")
        link (str (fs/path other "link"))
        _ (fs/create-sym-link link root)
        relative (str (fs/relativize (fs/absolutize (fs/cwd)) (fs/absolutize root)))]
    (is (= (write/lock-path root) (write/lock-path link) (write/lock-path relative)
           (write/lock-path (str root "/."))))
    (is (not (str/starts-with? (write/lock-path root) (str (fs/canonicalize root)))))
    (authoring/save-documents! root [{:path "a.md" :content "a\n"}] {})
    (is (= ["a.md"] (mapv #(str (fs/file-name %)) (fs/list-dir root))))))

(deftest cooperative-write-lock-contention-test
  (let [root (ktu/temp-dir "kimun-write-lock-")
        lock-path (write/lock-path root)
        entered (promise)
        release (promise)
        holder (future
                 (write/with-write-lock! lock-path {:timeout-ms 2000}
                   (fn []
                     (deliver entered true)
                     @release)))]
    (try
      (is (true? (deref entered 2000 false)))
      (is (= :write/lock-timeout
             (try
               (write/with-write-lock! lock-path {:timeout-ms 120} (fn [] :should-not-run))
               (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))
      (finally
        (deliver release true)))
    @holder
    (is (= :ok (write/with-write-lock! lock-path {:timeout-ms 1000} (fn [] :ok))))))

(deftest sdk-save-many-enforces-hooks-readonly-and-logs-prov-activity
  (let [root (ktu/temp-dir "kimun-sdk-save-many-")]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "docs" "a.md")) "init-a\n")
    (spit (str (fs/path root "kimun" "policy.clj"))
          (str "(ns tx.policy)\n"
               "(def-hook no-forbidden \"Reject forbidden marker\"\n"
               "  {:on #{:before-write} :effect :reject :scope :write-inside\n"
               "   :run (fn [{:keys [text]}]\n"
               "          (when (.contains (str text) \"FORBIDDEN\") {:reject \"forbidden marker rejected\"}))})\n"))
    (testing "Read-only session blocks `save-many!`"
      (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true :read-only true})]
        (try
          (is (= :eval/read-only
                 (try
                   (session/eval! session "(save-many! [{:path \"docs/a.md\" :content \"x\"}])")
                   (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))
          (finally (session/close! session)))))

    (testing "Hook rejection on second file keeps first file untouched"
      (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
        (try
          (is (thrown? clojure.lang.ExceptionInfo
                       (session/eval! session "(save-many! [{:path \"docs/a.md\" :content \"ok\"} {:path \"docs/b.md\" :content \"FORBIDDEN\"}])")))
          (is (= "init-a\n" (slurp (str (fs/path root "docs" "a.md")))))
          (is (not (fs/exists? (fs/path root "docs" "b.md"))))
          (finally (session/close! session)))))

    (testing "Successful `save-many!` commits atomically and logs `prov:Activity`"
      (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
        (try
          (let [res (:value (session/eval! session
                                           "(save-many! [{:path \"docs/a.md\" :content \"v2\\n\"} {:path \"docs/b.md\" :content \"created\\n\"}] {:actor \"alice\"})"))
                acts (session/activities session)]
            (is (true? (:ok res)))
            (is (= "v2\n" (slurp (str (fs/path root "docs" "a.md")))))
            (is (= "created\n" (slurp (str (fs/path root "docs" "b.md")))))
            (is (= 1 (count acts)))
            (is (= "alice" (:actor (first acts))))
            (is (= ["docs/a.md" "docs/b.md"] (:generated (first acts)))))
          (finally (session/close! session)))))))
