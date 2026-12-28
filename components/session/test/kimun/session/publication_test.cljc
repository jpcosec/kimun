(ns kimun.session.publication-test
  "A project is stored in its database without being asked to, after the call that
   changed it answers."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.graph-store.interface :as graph-store]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(defn- project!
  "A directory with one governed declaration and one document it reads."
  []
  (let [dir (str (ktu/temp-dir "kimun-publication-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "m.clj"))
          (str "(ns eng.m)\n(relation mentions \"mentions\")\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [{:keys [path text]}]\n"
               "    (doseq [[_ t] (re-seq #\"@(\\w+)\" text)] (mentions path (symbol t)))))\n"))
    (spit (str (fs/path dir "docs" "a.md")) "@One\n")
    dir))

(defn- stored
  "What the database of `proj` holds, read without opening the project."
  [proj]
  (let [store (graph-store/open-store {:dir (project-session/database-dir proj)
                                       :branch (project-session/branch proj)})]
    (try (set (map (juxt :r :a :b) (:propositions (graph-store/latest-db store))))
         (finally (graph-store/release-store! store)))))

(defn- held-publications
  "Calls `(f release!)` with every publication waiting until `release!` is called."
  [f]
  (let [gate (promise)
        publish database/publish!]
    (with-redefs [database/publish! (fn [conn m] (deref gate 60000 nil) (publish conn m))]
      (try (f #(deliver gate true))
           (finally (deliver gate true))))))

(defn- propositions [s]
  (set (map (juxt :r :a :b) (:propositions (:db (session/snapshot s))))))

(defn- opened
  "`[engine-mode propositions]` of the project opened again."
  [proj]
  (let [s (:session (project-session/open-project-session proj {}))]
    (try [(:engine-mode @(:state s)) (propositions s)]
         (finally (session/close! s)))))

(defn- from-files [proj]
  (let [s (:session (project-session/open-project-session proj {:memory true}))]
    (try (propositions s)
         (finally (session/close! s)))))

(deftest the-call-answers-before-the-publication-and-closing-waits-for-it
  (let [proj (project!)]
    (held-publications
     (fn [release!]
       (let [{:keys [session]} (project-session/open-project-session proj {})
             closing (do (is (= :database (project-session/session-backend session)))
                         (future (session/close! session)))]
         (is (= ::waiting (deref closing 300 ::waiting)) "closing waits for what is left")
         (release!)
         (is (nil? (deref closing 60000 ::waiting))))))
    (is (not (fs/exists? (fs/path proj ".kimun"))) "nothing creates .kimun/")
    (is (= [:noop (from-files proj)] (opened proj)))))

(deftest changes-in-a-row-leave-the-database-as-the-files
  (let [proj (project!)
        change! (fn [s text]
                  (spit (str (fs/path proj "docs" "a.md")) text)
                  (project-session/apply-incremental-files!
                   (project-session/project-root proj) s #{"docs/a.md"} ["docs/a.md"] {}))]
    (held-publications
     (fn [release!]
       (let [{:keys [session]} (project-session/open-project-session proj {})]
         (change! session "@Two\n")
         (change! session "@Three\n")
         (release!)
         (session/close! session))))
    (is (= (from-files proj) (stored proj)))))

(deftest a-process-that-keeps-its-databases-open-does-not-wait-when-closing
  (let [proj (project!)]
    (held-publications
     (fn [release!]
       (graph-store/keep-stores-open!)
       (let [{:keys [session]} (project-session/open-project-session proj {})]
         (is (nil? (deref (future (session/close! session)) 10000 ::waiting)))
         (release!)
         (graph-store/close-stores!))))
    (is (= :noop (first (opened proj))))))

(defn- leave-half-written!
  "Writes on the database of `proj` what a load that was cut off leaves: a
   proposition, in a transaction that is not a publication."
  [proj]
  (let [conn (database/open {:storage-dir (project-session/database-dir proj)
                             :branch (project-session/branch proj)})]
    (try
      (database/transact!
       conn
       [{:db/id "r" :entity/id "term:ghost" :entity/kind :term :term/name "ghost" :rel/name "ghost"}
        {:entity/id "prop:ghost" :entity/kind :proposition :prop/id "ghost"
         :prop/r "r" :prop/a "r" :prop/b "r" :prop/seq 0}])
      (finally (database/close! conn)))))

(deftest a-publication-cut-off-is-made-again-from-the-files
  (let [proj (project!)]
    (testing "nothing got written, or a first load was left half written"
      (with-redefs [database/publish! (fn [_ _] (throw (ex-info "cut" {})))]
        (session/close! (:session (project-session/open-project-session proj {}))))
      (leave-half-written! proj)
      (is (= [:rebuild (from-files proj)] (opened proj))))
    (is (= [:noop (from-files proj)] (opened proj)))
    (is (= (from-files proj) (stored proj)) "nothing of what was left half written")
    (testing "a later load left half written is not read: what is published is"
      (leave-half-written! proj)
      (is (= [:noop (from-files proj)] (opened proj)))
      (is (= (from-files proj) (stored proj))))))
