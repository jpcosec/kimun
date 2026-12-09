(ns kimun.ops.plugins-incremental-test
  "`kimun.ops.plugins/apply-incremental-files!` on a project that declares
   `def-projection`s: editing a linked document updates its projection facts
   without re-evaluating the declarations, and the session (db and engine) ends
   equal to a freshly opened one."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.lib.session.session :as session]
            [kimun.ops.plugins :as plugins]
            [kimun.test-util :as ktu]))

(defn- facts
  "The propositions of `session` as a set of `[r a b how by]`, order aside."
  [session]
  (into #{} (map (juxt :r :a :b :how :by)) (:propositions (:db (session/snapshot session)))))

(defn- engine-ids
  "The proposition ids the attached engine answers for."
  [session]
  (:value (session/eval! session '(set (map first (d-q '[:find ?id :where [?p :prop/id ?id]]))))))

(defn- check-incremental-projection-sync [engine-opts]
  (let [tmp (ktu/temp-dir "kimun-incr-proj-")
        _ (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
        note (str (fs/path tmp "notes" "note-alpha.md"))
        info (plugins/open-project-session tmp engine-opts)
        s (:session info)
        decl-before (:declarations (session/snapshot s))]
    (try
      (spit note (str/replace (slurp note) "# Alpha Note" "# Alpha Renamed"))
      (plugins/apply-incremental-files! tmp s #{"notes/note-alpha.md"} ["notes/note-alpha.md"]
                                        {:readers-cache (:readers-cache info)})
      (let [fresh (:session (plugins/open-project-session tmp {:memory true}))
            titles (fn [ss]
                     (set (for [[_ _ b] (facts ss)
                                :let [v (if (map? b) (:value b) b)]
                                :when (and (string? v) (str/includes? v "Alpha"))]
                            v)))]
        (testing "the edited title replaces the old one"
          (is (contains? (titles s) "Alpha Renamed"))
          (is (not (contains? (titles s) "Alpha Note"))))
        (testing "db and engine equal a freshly opened session"
          (is (= (facts fresh) (facts s)))
          (is (= (engine-ids fresh) (engine-ids s))))
        (testing "declarations were not re-evaluated"
          (is (identical? decl-before (:declarations (session/snapshot s))))))
      (finally
        (session/close! s)
        (fs/delete-tree tmp)))))

(deftest projection-documents-sync-incrementally
  (testing "memory engine" (check-incremental-projection-sync {:memory true}))
  (testing "datalevin engine" (check-incremental-projection-sync {:datalevin true})))

(defn- full-ingests
  "Runs `f` counting the full projection re-ingests it triggers."
  [f]
  (let [n (atom 0)
        orig @#'plugins/refresh-all-projections]
    (with-redefs-fn {#'plugins/refresh-all-projections (fn [& args] (swap! n inc) (apply orig args))}
      f)
    @n))

(deftest projection-sync-reads-only-what-changed
  (let [tmp (ktu/temp-dir "kimun-incr-proj2-")
        _ (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
        info (plugins/open-project-session tmp {:memory true})
        s (:session info)
        path #(str (fs/path tmp "notes" %))
        sync! (fn [retract changed]
                (full-ingests #(plugins/apply-incremental-files! tmp s (set retract) changed
                                                                 {:readers-cache (:readers-cache info)})))
        same-as-fresh? (fn []
                         (let [fresh (:session (plugins/open-project-session tmp {:memory true}))]
                           (and (= (facts fresh) (facts s))
                                (= (engine-ids fresh) (engine-ids s)))))]
    (try
      (testing "a body edit reads only that document"
        (spit (path "note-beta.md") (str/replace (slurp (path "note-beta.md")) "# Beta Note" "# Beta Edited"))
        (is (zero? (sync! ["notes/note-beta.md"] ["notes/note-beta.md"])))
        (is (same-as-fresh?)))
      (testing "a renamed id (beta references alpha) re-ingests everything"
        (spit (path "note-alpha.md") (str/replace (slurp (path "note-alpha.md")) "id: note-alpha" "id: note-alpha2"))
        (is (= 1 (sync! ["notes/note-alpha.md"] ["notes/note-alpha.md"])))
        (is (same-as-fresh?)))
      (testing "a new linked document re-ingests everything"
        (spit (path "note-gamma.md") (str/replace (slurp (path "note-beta.md")) "id: note-beta" "id: note-gamma"))
        (is (= 1 (sync! ["notes/note-gamma.md"] ["notes/note-gamma.md"])))
        (is (same-as-fresh?)))
      (testing "a deleted linked document re-ingests everything"
        (fs/delete (path "note-gamma.md"))
        (is (= 1 (sync! ["notes/note-gamma.md"] [])))
        (is (same-as-fresh?)))
      (testing "a file no projection reads touches no projection"
        (spit (str (fs/path tmp "README.md")) "# readme\n")
        (is (zero? (sync! ["README.md"] ["README.md"])))
        (is (same-as-fresh?)))
      (finally
        (session/close! s)
        (fs/delete-tree tmp)))))
