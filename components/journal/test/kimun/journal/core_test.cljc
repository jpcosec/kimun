(ns kimun.journal.core-test
  "K1: provenance and revert for every write — the funnel, the activity log in
   `refs/kimun/activities` (fallback `.kimun/activities/`), LIFO revert with
   conflict diffs, external roots, the SDK writers, the `:after-activity`
   hook and the prov mirror rebuilt on reload."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.git.core :as git-core]
            [kimun.journal.core :as activity]
            [kimun.journal.interface.journal :as activity-iface]
            [kimun.project-files.interface.sdk :as project-files-sdk]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group project-files-sdk/group journal-sdk/group] []))

(defn- git-in! [dir & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git " (str/join " " args) " failed: " (:err r)) {:args args})))
    (:out r)))

(defn- git-project!
  "A temp git repository with one committed file and `.kimun/` ignored."
  []
  (let [root (ktu/temp-dir "kimun-k1-")]
    (git-in! root "init" "-q")
    (git-in! root "config" "user.email" "t@example.com")
    (git-in! root "config" "user.name" "tester")
    (spit (str (fs/path root ".gitignore")) ".kimun/\n")
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "docs" "base.md")) "base\n")
    (git-in! root "add" "-A")
    (git-in! root "commit" "-qm" "init")
    root))

(defn- porcelain [root]
  (str/trim (git-in! root "status" "--porcelain")))

(defn- err-type [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest record-write-stores-recoverable-versions-and-keeps-git-status-clean
  (let [root (git-project!)
        before-status (porcelain root)
        r1 (activity/record-write! root [{:path "docs/a.md" :content "one\n"}]
                                   {:op :write-file! :actor "alice" :group "g1" :reason "first"})
        act1 (:activity r1)]
    (is (some? (:id act1)))
    (is (= "alice" (:actor act1)))
    (is (= :write-file! (:op act1)))
    (is (= "g1" (:group act1)))
    (is (= :absent (get-in act1 [:entries 0 :before])))
    (is (string? (get-in act1 [:entries 0 :after :sha256])))
    (is (string? (get-in act1 [:entries 0 :after :git-blob])) "the version is stored as a git blob")
    (is (= "one\n" (String. ^bytes (activity/blob-bytes root act1 0 :after) "UTF-8"))
        "the after content is recoverable from the log")
    (let [r2 (activity/record-write! root [{:path "docs/a.md" :content "two\n"}]
                                     {:op :write-file! :actor "bob" :group "g1"})]
      (is (= "one\n" (String. ^bytes (activity/blob-bytes root (:activity r2) 0 :before) "UTF-8")))
      (testing "the log is one commit per activity, chained, outside the tree"
        (let [log (git-in! root "log" "--format=%H %P" "refs/kimun/activities")]
          (is (= 2 (count (str/split-lines (str/trim log))))))
        (is (str/includes? (git-in! root "ls-tree" "-r" "--name-only" "refs/kimun/activities")
                           "entries/0/after")))
      (testing "filters"
        (is (= 2 (count (activity/filter-activities root {:group "g1"}))))
        (is (= 1 (count (activity/filter-activities root {:actor "alice"}))))
        (is (= 2 (count (activity/filter-activities root {:path "docs/a.md"}))))
        (is (= [] (activity/filter-activities root {:since "2999-01-01T00:00:00Z"}))))
      (testing "LIFO revert of the group"
        (let [res (activity/revert! root {:group "g1"} {:actor "carol"})]
          (is (= :reverted (:status res)))
          (is (= [(:id (:activity r2)) (:id act1)] (:reverted res)) "newest first")
          (is (= [(:id (:activity r2)) (:id act1)] (get-in res [:activity :reverts])))
          (is (not (fs/exists? (fs/path root "docs" "a.md"))))
          (is (= before-status (porcelain root))
              "invariant: git status after reverting is byte-identical to before the writes"))
        (testing "reverting again is idempotent and writes nothing"
          (let [n (count (activity/read-activities root))
                res (activity/revert! root {:group "g1"} {})]
            (is (= :already-reverted (:status res)))
            (is (= #{(:id (:activity r2)) (:id act1)} (set (:already-reverted res))))
            (is (= n (count (activity/read-activities root))))))))))

(deftest revert-conflict-writes-nothing-and-diffs
  (let [root (git-project!)
        r1 (activity/record-write! root [{:path "docs/a.md" :content "expected\n"}] {:op :write-file!})
        r2 (activity/record-write! root [{:path "docs/b.md" :content "b\n"}] {:op :write-file!})]
    (spit (str (fs/path root "docs" "a.md")) "tampered\n")
    (let [ex (try (activity/revert! root [(:id (:activity r2)) (:id (:activity r1))] {})
                  nil
                  (catch clojure.lang.ExceptionInfo e e))
          conflicts (:conflicts (ex-data ex))]
      (is (= :write/conflict (:type (ex-data ex))))
      (is (= 1 (count conflicts)))
      (is (str/includes? (get-in conflicts [0 :diff]) "-expected"))
      (is (str/includes? (get-in conflicts [0 :diff]) "+tampered")))
    (is (= "tampered\n" (slurp (str (fs/path root "docs" "a.md")))) "nothing was written")
    (is (fs/exists? (fs/path root "docs" "b.md"))))
  (testing "an :after :absent that now exists conflicts too, diff vs empty"
    (let [root (git-project!)
          r1 (activity/record-write! root [{:path "docs/gone.md" :content "temp\n"}] {:op :write-file!})
          r2 (activity/delete-file! root "docs/gone.md" {:op :delete-file!})]
      (spit (str (fs/path root "docs" "gone.md")) "back again\n")
      (is (= :write/conflict (err-type #(activity/revert! root (:id (:activity r2)) {})))))))

(deftest created-dirs-are-removed-on-revert
  (let [root (git-project!)
        r (activity/record-write! root [{:path "deep/nested/dir/file.md" :content "x\n"}] {})]
    (is (fs/exists? (fs/path root "deep/nested/dir/file.md")))
    (activity/revert! root (:id (:activity r)) {})
    (is (not (fs/exists? (fs/path root "deep"))) "dirs created by the write are gone")))

(deftest external-roots-accept-declared-and-reject-the-rest
  (let [root (git-project!)
        ext (ktu/temp-dir "kimun-k1-ext-")]
    (testing "rejected without a declared root, writing nothing"
      (is (= :write/outside-roots
             (err-type #(activity/record-write! root [{:path (str (fs/path ext "o.md")) :content "x\n"}] {}))))
      (is (not (fs/exists? (fs/path ext "o.md")))))
    (testing "accepted under a root declared in kimun.include.edn, with provenance and revert"
      (spit (str (fs/path root "kimun.include.edn"))
            (str "{:include/version 1 :models [] :documents [] :include/external-roots [\""
                 ext "\"]}\n"))
      (let [r (activity/record-write! root [{:path (str (fs/path ext "o.md")) :content "outside\n"}]
                                      {:op :write-file! :actor "alice"})]
        (is (some? (:activity r)))
        (is (= (str (fs/path ext "o.md")) (get-in r [:activity :entries 0 :path])))
        (is (= "outside\n" (slurp (str (fs/path ext "o.md")))))
        (activity/revert! root (:id (:activity r)) {})
        (is (not (fs/exists? (fs/path ext "o.md"))))))
    (testing "accepted from opts too"
      (let [r (activity/record-write! root [{:path (str (fs/path ext "p.md")) :content "p\n"}]
                                      {:external-roots [ext]})]
        (is (some? (:activity r)))))))

(deftest non-git-fallback-records-and-reverts
  (let [root (ktu/temp-dir "kimun-k1-nogit-")]
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "docs" "a.md")) "v1\n")
    (let [r (activity/record-write! root [{:path "docs/a.md" :content "v2\n"}] {:op :write-file! :actor "alice"})]
      (is (some? (:activity r)))
      (is (fs/regular-file? (fs/path root ".kimun" "activities" (str (:id (:activity r))) "activity.edn")))
      (is (= "v1\n" (String. ^bytes (activity/blob-bytes root (:activity r) 0 :before) "UTF-8")))
      (activity/revert! root (:id (:activity r)) {})
      (is (= "v1\n" (slurp (str (fs/path root "docs" "a.md")))))
      (is (= 2 (count (activity/read-activities root)))))))

(deftest sdk-writers-all-record-activities
  (let [root (git-project!)]
    (spit (str (fs/path root "guide.md")) "# G\n\ntext\n")
    (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
      (try
        (let [ev (fn [s] (:value (session/eval! session s)))]
          (is (some? (:activity (ev "(write-file! \"docs/a.md\" \"a\\n\" {:actor \"alice\" :group \"sdk\"})"))))
          (is (some? (:activity (ev "(save-blocks! \"docs/b.md\" [{:content \"b\"}])"))))
          (is (some? (:activity (ev "(save-many! [{:path \"docs/c.md\" :content \"c\\n\"}] {:actor \"alice\"})"))))
          (is (true? (:added (ev "(declare-add! \"kimun/rels.clj\" \"(relation alpha \\\"A.\\\" {:kind :annotation})\" {:context \"demo\" :by \"alice\"})"))))
          (is (some? (:activity (ev "(declare-add! \"kimun/rels.clj\" \"(relation beta \\\"B.\\\" {:kind :annotation})\" {:by \"alice\"})"))))
          (is (some? (:activity (ev "(delete-file! \"docs/c.md\")"))))
          (is (not (fs/exists? (fs/path root "docs/c.md"))))
          (let [ops (mapv :op (activity/read-activities root))]
            (is (every? #(some #{%} ops) [:write-file! :save-blocks! :save-many! :declare-add! :delete-file!])
                (str "recorded ops: " (pr-str ops))))
          (testing "the SDK activities/activity/revert! surface"
            (is (= 1 (count (ev "(activities {:group \"sdk\"})"))))
            (let [id (:id (first (ev "(activities {:group \"sdk\"})")))
                  one (ev (str "(activity \"" id "\")"))]
              (is (= id (:id one))))
            (let [res (ev "(revert! {:group \"sdk\"} {:actor \"alice\"})")]
              (is (= :reverted (:status res)))
              (is (not (fs/exists? (fs/path root "docs/a.md"))))))
          (testing "the write's answer carries :activity (write-file!)"
            (is (some? (:activity (ev "(write-file! \"docs/z.md\" \"z\\n\")"))))))
        (finally (session/close! session))))))

(deftest after-activity-hook-fires-and-mirror-rebuilds-on-reload
  (let [root (git-project!)]
    (fs/create-dirs (fs/path root "kimun"))
    (spit (str (fs/path root "kimun" "policy.clj"))
          (str "(ns act.policy)\n"
               "(relation seen \"An activity happened.\" {:kind :annotation})\n"
               "(def-hook act-seen \"See activities\"\n"
               "  {:on #{:after-activity} :effect :calculate :scope :calculate\n"
               "   :run (fn [_] {:propositions [[\"act.policy/seen\" {:term \"act\"} \"x\"]]})})\n"))
    (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
      (try
        (let [_ (:value (session/eval! session "(write-file! \"docs/a.md\" \"a\\n\" {:actor \"alice\"})"))
              db (:db (session/snapshot session))]
          (is (some #(and (= :calculated (:how %)) (= "act.policy/seen" (:r %))) (:propositions db))
              ":after-activity hook fired and its proposition landed in the session")
          (is (= 1 (count (session/activities session))))
          (is (some? (:activity-id (first (session/activities session))))))
        (finally (session/close! session))))
    (testing "a fresh session rebuilds the mirror from the ref on reload"
      (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
        (try
          (is (= 0 (count (session/activities session))))
          (:value (session/eval! session "(reload!)"))
          (is (= 1 (count (session/activities session))))
          (finally (session/close! session)))))))

(defn- count-git-runs
  "Runs `(f)` and answers `[n result]`: `n` is how many git processes (calls to
   `kimun.git.core/run`, the only place that runs git) `(f)` launched."
  [f]
  (let [n (atom 0)
        orig git-core/run]
    (with-redefs [git-core/run (fn [& args] (swap! n inc) (apply orig args))]
      (let [r (f)] [@n r]))))

(defn- project-with-activities
  "A git project with `n` activities in the log, one file each; the first carries a
   multi-byte (UTF-8) `:reason`."
  [n]
  (let [root (git-project!)]
    (dotimes [i n]
      (activity/record-write! root [{:path (str "docs/f" i ".md") :content (str "c" i "\n")}]
                              (cond-> {:op :write-file! :actor "alice"}
                                (zero? i) (assoc :reason "revisión con tildes: áéíóú ñ"))))
    root))

(defn- git-count-of-one-reload
  "Opens a session over `root` and answers `[n mirrored]`: the git processes of one
   `reload!` and how many activities the mirror holds after it."
  [root]
  (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
    (try
      (let [[n _] (count-git-runs #(session/eval! session "(reload!)"))]
        [n (count (session/activities session))])
      (finally (session/close! session)))))

(deftest reload-launches-the-same-number-of-git-processes-with-5-and-50-activities
  (let [[n5 m5] (git-count-of-one-reload (project-with-activities 5))
        [n50 m50] (git-count-of-one-reload (project-with-activities 50))]
    (is (= 5 m5) "the reload mirrored every activity of the small history")
    (is (= 50 m50) "the reload mirrored every activity of the big history")
    (is (pos? n5))
    (is (= n5 n50)
        (str "git processes of one reload! must not depend on the history length: "
             "5 activities=" n5 " 50 activities=" n50))))

(deftest log-with-multi-byte-content-reads-every-activity-intact-and-oldest-first
  (let [root (project-with-activities 8)
        acts (activity/read-activities root)]
    (is (= 8 (count acts)))
    (is (= (mapv #(str "docs/f" % ".md") (range 8))
           (mapv #(get-in % [:entries 0 :path]) acts))
        "oldest first, none lost to the byte cutting of the batch protocol")
    (is (= "revisión con tildes: áéíóú ñ" (:reason (first acts))))))

(deftest a-commit-of-the-ref-without-activity-edn-is-skipped
  (let [root (project-with-activities 2)
        tip (str/trim (git-in! root "rev-parse" "refs/kimun/activities"))
        tree-r (process/shell {:out :string :err :string :continue true :dir (str root) :in ""}
                             "git" "hash-object" "-t" "tree" "--stdin")
        tree (str/trim (:out tree-r))
        ;; a commit chained to the tip whose tree has no activity.edn
        rogue (str/trim (git-in! root "commit-tree" tree "-p" tip "-m" "rogue"))]
    (git-in! root "update-ref" "refs/kimun/activities" rogue tip)
    (let [acts (activity/read-activities root)]
      (is (= 2 (count acts)) "the rogue commit is skipped, the rest reads intact")
      (is (= (mapv #(str "docs/f" % ".md") (range 2))
             (mapv #(get-in % [:entries 0 :path]) acts))))))

(deftest interface-surface-exists
  (is (fn? activity-iface/record-write!))
  (is (fn? activity-iface/revert!))
  (is (fn? activity-iface/delete-file!))
  (is (fn? activity-iface/filter-activities)))

(deftest record-write-holds-the-write-lock-until-it-restores
  (let [root (ktu/temp-dir "kimun-k1-lock-")
        file (str (fs/path root "a.md"))
        other (atom nil)]
    (spit file "base\n")
    (is (= :test/boom
           (err-type
            #(activity/record-write!
              root [{:path "a.md"}]
              {:write-fn (fn [_]
                           (reset! other @(future
                                            (or (err-type (fn []
                                                            (activity/record-write! root [{:path "a.md" :content "theirs\n"}]
                                                                                    {:timeout-ms 100})))
                                                :written)))
                           (throw (ex-info "boom" {:type :test/boom})))}))))
    (is (= :write/lock-timeout @other) "no other writer gets in between the snapshot and the restore")
    (is (= "base\n" (slurp file)))))

(deftest record-write-leaves-what-another-wrote-when-its-own-write-conflicts
  (let [root (ktu/temp-dir "kimun-k1-conflict-")
        file (str (fs/path root "a.md"))]
    (spit file "base\n")
    (is (= :authoring/conflict
           (err-type
            #(activity/record-write!
              root [{:path "a.md"}]
              {:write-fn (fn [_]
                           (spit file "theirs\n")
                           (throw (ex-info "changed" {:type :authoring/conflict})))}))))
    (is (= "theirs\n" (slurp file)))))

(deftest a-write-adds-nothing-to-the-tree-and-excludes-the-same-root-by-another-name
  (let [root (ktu/temp-dir "kimun-k1-where-")
        _ (git-in! root "init" "-q")
        link (str (fs/path (ktu/temp-dir "kimun-k1-link-") "link"))
        _ (fs/create-sym-link link root)
        other (atom nil)]
    (activity/record-write!
     root [{:path "a.md"}]
     {:write-fn (fn [_]
                  (spit (str (fs/path root "a.md")) "a\n")
                  (reset! other @(future
                                   (err-type (fn []
                                               (activity/record-write! link [{:path "b.md" :content "b\n"}]
                                                                       {:timeout-ms 100})))))
                  nil)})
    (is (= :write/lock-timeout @other))
    (is (= "?? a.md" (porcelain root)))
    (is (not (fs/exists? (fs/path root ".kimun"))))))
