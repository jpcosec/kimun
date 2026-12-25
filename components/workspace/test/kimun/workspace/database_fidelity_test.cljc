(ns kimun.workspace.database-fidelity-test
  "Whatever happened before, what a session opened from the database answers is what one
   built from the files answers: random sequences of changes, syncs, closes, crashes
   between writes and branch switches. `KIMUN_FIDELITY_SEEDS` and `KIMUN_FIDELITY_STEPS`
   make the run longer."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.watermark.interface :as watermark]
            [kimun.workspace.interface :as ws]))

(def ^:private reading
  (str "(ns seen \"Read.\" {:iri \"urn:seen:\" :how :declared :by \"test\"})\n"
       "(relation tag-used \"A is used.\" {:kind :datatype})\n"
       "(relation titled \"Title of A.\" {:kind :datatype})\n"
       "(reading (files \"notes/*.md\")\n"
       "  (fn [doc]\n"
       "    (when-let [f (:front doc)]\n"
       "      (doseq [t (get f \"tags\")] (tag-used (symbol t) \"yes\"))\n"
       "      (when-let [id (get f \"id\")] (titled (symbol id) (str (get f \"priority\")))))))\n"))

(def ^:private ids ["note-a" "note-b" "note-c" "note-d"])

(defn- pick [^java.util.Random r coll] (nth coll (.nextInt r (count coll))))

(defn- note-text [^java.util.Random r id]
  (case (.nextInt r 10)
    0 "---\nid: [broken\n---\n# X\n"
    1 "# No frontmatter\n"
    (str "---\nid: " id
         "\nstatus: " (pick r ["draft" "active" "draft" "active" "invented"])
         "\npriority: " (.nextInt r 3)
         (when (.nextBoolean r) (str "\ndepends_on:\n- " (pick r ids)))
         (when (pos? (.nextInt r 3)) (str "\ntags:\n- " (pick r ["x" "x" "y"])))
         "\n---\n\n# " id "\n\n## Body\n\nText " (.nextInt r 5) ".\n")))

(defn- git! [root & args]
  (apply process/shell {:dir root :out :string :err :string :continue true}
         "git" "-c" "user.name=t" "-c" "user.email=t@t" args))

(defn- notes [root]
  (sort (map str (fs/glob root "notes/*.md"))))

(defn- answers
  "What the session of `info` says: every proposition and every document with problems."
  [{:keys [session] :as info}]
  {:propositions (into (sorted-set)
                       (map (fn [p]
                              (pr-str [(:r p) (:a p) (:b p) (:context p) (:how p)
                                       (when (= :observed (:how p))
                                         (sort (distinct (keep :path (cons (:source p) (:sources p))))))])))
                       (:propositions (:db (session/snapshot session))))
   :problems (into (sorted-set)
                   (map (juxt :path (comp str :type) (comp str :field)))
                   (concat (:reading-rows (session/remembered session))
                           (project-session/projection-problems session)))})

(defn- fresh [root]
  (project-session/with-project-session root {:memory true} answers))

(defn- sync! [root state]
  (ws/ensure-session! root state (ws/session-key root {}) (ws/current-signature! root state) {}))

(defn- close! [state]
  (doseq [{:keys [session]} (vals (:sessions @state))]
    (session/close! session)))

(defn- database-copy
  "A copy of the database directory of `root` as it is now, nil without one."
  [root]
  (let [dir (project-session/database-dir root)]
    (when (fs/exists? dir)
      (let [copy (str (ktu/temp-dir "kimun-db-"))]
        (fs/copy-tree dir copy {:replace-existing true})
        copy))))

(defn- restore! [root copy keep-problems?]
  (let [dir (project-session/database-dir root)
        problems (when keep-problems?
                   (into {} (for [f (fs/glob dir "problems-*")] [(str f) (slurp (str f))])))]
    (fs/delete-tree dir)
    (fs/copy-tree copy dir)
    (doseq [[f text] problems] (spit f text))))

(defn- run-sequence
  "Runs `steps` random steps from `seed`; returns the first difference, nil without one."
  [seed steps]
  (let [r (java.util.Random. seed)
        root (str (fs/real-path (ktu/temp-dir "kimun-fidelity-")))
        state (atom (ws/new-state))
        done (atom [])
        note #(str (fs/path root "notes" (str % ".md")))
        check (fn [live]
                (let [a (answers live) b (fresh root)]
                  (when-not (= a b)
                    {:seed seed :steps @done
                     :only-database (into {} (for [k (keys a)] [k (remove (k b) (k a))]))
                     :only-fresh (into {} (for [k (keys a)] [k (remove (k a) (k b))]))})))
        reopen! (fn [] (close! @state) (reset! state (ws/new-state)) (check (sync! root @state)))]
    (try
      (fs/copy-tree "test/fixtures/projection" root)
      (run! fs/delete (fs/glob root "notes/*.md"))
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (doseq [id ids] (spit (note id) (note-text r id)))
      (git! root "init" "-q" "-b" "main")
      (git! root "add" "-A")
      (git! root "commit" "-qm" "start")
      (git! root "branch" "other")
      (or (reopen!)
          (loop [i 0]
            (when (< i steps)
              (let [id (pick r ids)
                    step (pick r [:edit :edit :edit :create :delete :rename :revert :commit
                                  :query :query :query :reopen :reopen :crash :declare :branch])
                    existing (notes root)
                    _ (swap! done conj [step id])
                    found (case step
                            (:edit :create) (spit (note id) (note-text r id))
                            :delete (fs/delete-if-exists (note id))
                            :rename (when (seq existing)
                                      (fs/move (pick r existing) (note (str "moved-" (.nextInt r 3)))
                                               {:replace-existing true}))
                            :revert (git! root "checkout" "-q" "--" "notes")
                            :commit (do (git! root "add" "-A") (git! root "commit" "-qm" "step"))
                            :query (check (sync! root @state))
                            :reopen (reopen!)
                            ;; a process that dies after syncing: the database loses the
                            ;; publication, and the file of problems is written or not
                            :crash (let [_ (reopen!)
                                         _ (close! @state)
                                         before (database-copy root)
                                         _ (reset! state (ws/new-state))
                                         _ (sync! root @state)
                                         _ (spit (note id) (note-text r id))
                                         _ (sync! root @state)
                                         _ (close! @state)]
                                     (when before (restore! root before (.nextBoolean r)))
                                     (when (.nextBoolean r) (git! root "checkout" "-q" "--" "notes"))
                                     (reset! state (ws/new-state))
                                     (check (sync! root @state)))
                            :declare (let [f (fs/path root "kimun" "hand.clj")]
                                       (if (fs/exists? f)
                                         (fs/delete f)
                                         (spit (str f) "(ns hand (:require [seen :refer [titled]]))\n(titled hand \"h\")\n")))
                            :branch (do (git! root "add" "-A")
                                        (git! root "commit" "-qm" "branch")
                                        (git! root "checkout" "-q" (pick r ["main" "other"]))))]
                (or (when (map? found) (when (:seed found) found))
                    (recur (inc i))))))
          (reopen!))
      (finally
        (close! @state)
        (fs/delete-tree (project-session/database-dir root))
        (fs/delete-tree root)))))

(defn- setting [name default]
  (or (some-> (System/getenv name) parse-long) default))

(deftest the-database-answers-what-the-files-say
  (doseq [seed (range 1 (inc (setting "KIMUN_FIDELITY_SEEDS" 1)))]
    (testing (str "seed " seed)
      (is (nil? (run-sequence seed (setting "KIMUN_FIDELITY_STEPS" 14)))))))

(deftest what-was-edited-live-and-reverted-while-down-is-not-answered
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-revert-")))
        state (atom (ws/new-state))
        note (str (fs/path root "notes" "a.md"))
        write! #(spit note (str "---\nid: a\npriority: " % "\n---\n"))
        titles (fn [] (into [] (comp (filter #(= "seen/titled" (:r %))) (map (comp str :b)))
                            (:propositions (:db (session/snapshot (:session (sync! root @state)))))))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (write! 1)
      (git! root "init" "-q")
      (is (= ["1"] (titles)))
      (write! 22)
      (is (= ["22"] (titles)) "synced live")
      (close! @state)
      (reset! state (ws/new-state))
      (write! 1)
      (is (= ["1"] (titles)))
      (finally
        (close! @state)
        (fs/delete-tree (project-session/database-dir root))
        (fs/delete-tree root)))))

(deftest what-two-files-say-outlives-an-edit-of-one-of-them
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-shared-")))
        state (atom (ws/new-state))
        write! (fn [n tag] (spit (str (fs/path root "notes" (str n ".md"))) (str "---\ntags: [" tag "]\n---\n")))
        used (fn [] (into #{} (comp (filter #(= "seen/tag-used" (:r %))) (map (comp :term :a)))
                          (:propositions (:db (session/snapshot (:session (sync! root @state)))))))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (write! "a" "x")
      (write! "b" "x")
      (is (= #{"x"} (used)))
      (write! "a" "changed")
      (is (= #{"x" "changed"} (used)) "b still says it")
      (write! "b" "other")
      (is (= #{"changed" "other"} (used)) "nobody says it any more")
      (write! "a" "other")
      (is (= #{"other"} (used)))
      (close! @state)
      (reset! state (ws/new-state))
      (fs/delete (str (fs/path root "notes" "a.md")))
      (is (= #{"other"} (used)) "from the database too")
      (finally
        (close! @state)
        (fs/delete-tree (project-session/database-dir root))
        (fs/delete-tree root)))))

(deftest the-mark-says-what-was-read-not-what-was-there-before
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-race-")))
        state (atom (ws/new-state))
        note (str (fs/path root "notes" "a.md"))
        write! #(spit note (str "---\nid: a\npriority: " % "\n---\n"))
        titles (fn [] (into [] (comp (filter #(= "seen/titled" (:r %))) (map (comp str :b)))
                            (:propositions (:db (session/snapshot (:session (sync! root @state)))))))
        reopen! (fn [] (close! @state) (reset! state (ws/new-state)))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (write! 1)
      (doseq [[what mark] [["a build" #'watermark/compute] ["a sync" #'watermark/observe]]]
        (testing what
          (let [original @mark]
            ;; the file changes between taking the mark and reading it
            (with-redefs-fn {mark (fn [& args] (let [wm (apply original args)] (write! 2) wm))}
              (fn []
                (if (= #'watermark/observe mark)
                  (do (write! 3) (titles))
                  (titles))))
            (write! (if (= #'watermark/observe mark) 3 1))
            (reopen!)
            (is (= [(if (= #'watermark/observe mark) "3" "1")] (titles)))
            (write! 1)
            (titles))))
      (finally
        (close! @state)
        (fs/delete-tree (project-session/database-dir root))
        (fs/delete-tree root)))))

(deftest an-edit-that-keeps-size-and-date-is-seen
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-touch-")))
        state (atom (ws/new-state))
        note (str (fs/path root "notes" "a.md"))
        write! #(spit note (str "---\nid: a\npriority: " % "\n---\n"))
        titles (fn [] (into [] (comp (filter #(= "seen/titled" (:r %))) (map (comp str :b)))
                            (:propositions (:db (session/snapshot (:session (sync! root @state)))))))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "kimun" "seen.clj")) reading)
      (write! 1)
      (is (= ["1"] (titles)))
      (let [date (fs/last-modified-time note)]
        (Thread/sleep 20)
        (write! 2)
        (fs/set-last-modified-time note date)
        (is (= date (fs/last-modified-time note))))
      (is (= ["2"] (titles)))
      (finally
        (close! @state)
        (fs/delete-tree (project-session/database-dir root))
        (fs/delete-tree root)))))
