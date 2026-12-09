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
