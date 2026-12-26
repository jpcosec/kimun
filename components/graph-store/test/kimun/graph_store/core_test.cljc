(ns kimun.graph-store.core-test
  "A store takes publications and writes them after the call returns, in order."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.graph-store.core :as core]
            [kimun.graph-store.interface :as graph-store]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.test-util.interface :as ktu]))

(defn- graph
  "A db saying `rel x b` for each `b`."
  [& bs]
  (db/transact (db/empty-db) host/host
               (into [{:op :def-relation :relation "rel" :doc "Rel"}]
                     (map (fn [b] {:op :assert :r "rel" :a 'x :b b}))
                     bs)))

(defn- held-publications
  "Calls `(f release!)` with every publication waiting until `release!` is called."
  [f]
  (let [gate (promise)
        publish database/publish!]
    (with-redefs [database/publish! (fn [conn m] (deref gate 60000 nil) (publish conn m))]
      (try (f #(deliver gate true))
           (finally (deliver gate true))))))

(defn- with-dir [f]
  (let [dir (str (ktu/temp-dir "kimun-graph-store-"))]
    (try (f dir)
         (finally (fs/delete-tree dir)))))

(defn- reread
  "`(f store)` over a store of `dir` opened anew."
  [dir f]
  (let [store (graph-store/open-store {:dir dir})]
    (try (f store)
         (finally (graph-store/release-store! store)))))

(deftest enqueue-returns-before-writing-and-releasing-waits
  (with-dir
    (fn [dir]
      (held-publications
       (fn [release!]
         (let [store (graph-store/open-store {:dir dir})
               _ (graph-store/enqueue! store (graph 'one) {:full-sync? true})
               _ (graph-store/enqueue! store (graph 'two) {:full-sync? true})
               _ (is (= (graph 'two) (graph-store/latest-db store)) "read as it will be")
               releasing (future (graph-store/release-store! store))]
           (is (= ::waiting (deref releasing 300 ::waiting)))
           (release!)
           (is (nil? (deref releasing 60000 ::waiting))))))
      (is (= (graph 'two) (reread dir core/stored-db))))))

(deftest a-process-that-keeps-its-databases-open-does-not-wait-when-releasing
  (with-dir
    (fn [dir]
      (held-publications
       (fn [release!]
         (graph-store/keep-stores-open!)
         (let [store (graph-store/open-store {:dir dir})]
           (graph-store/enqueue! store (graph 'one) {:full-sync? true})
           (is (nil? (deref (future (graph-store/release-store! store)) 10000 ::waiting)))
           (release!)
           (graph-store/close-stores!))))
      (is (= (graph 'one) (reread dir graph-store/latest-db))))))

(deftest a-publication-cut-off-reads-as-nothing-written
  (with-dir
    (fn [dir]
      (testing "released before the deadline let it write"
        (let [writing (promise)
              woken (promise)]
          (held-publications
           (fn [release!]
             (let [held database/publish!]
               (with-redefs [core/close-wait-ms 100
                             database/publish! (fn [conn m]
                                                 (deliver writing true)
                                                 (try (held conn m) (finally (deliver woken true))))]
                 (let [store (graph-store/open-store {:dir dir})]
                   (graph-store/enqueue! store (graph 'one) {:full-sync? true})
                   ;; one that had not begun when the store closes never writes
                   (is (true? (deref writing 60000 ::not-begun)))
                   (graph-store/release-store! store)
                   ;; the writer wakes up with the store already closed
                   (release!)
                   (is (true? (deref woken 60000 ::asleep)))
                   (Thread/sleep 200)))))))
        (is (re-find #"closed before" (str (graph-store/publish-error dir "main"))))
        (is (nil? (reread dir graph-store/latest-db))))
      (testing "a database left half written"
        (reread dir #(graph-store/enqueue! % (graph 'one) {:full-sync? true}))
        (with-redefs [database/complete? (constantly false)]
          (is (nil? (reread dir graph-store/latest-db))))))))

(deftest a-publication-that-fails-is-kept-until-one-succeeds
  (with-dir
    (fn [dir]
      (with-redefs [database/publish! (fn [_ _] (throw (ex-info "no room" {})))]
        (reread dir #(graph-store/enqueue! % (graph 'one) {:full-sync? true})))
      (is (= "no room" (graph-store/publish-error dir "main")))
      (let [store (graph-store/open-store {:dir dir})]
        (is (= "no room" (graph-store/store-error store)))
        (graph-store/enqueue! store (graph 'one) {:full-sync? true})
        (graph-store/release-store! store))
      (is (nil? (graph-store/publish-error dir "main"))))))

(deftest activities-of-a-failed-publication-go-with-the-next-one
  (with-dir
    (fn [dir]
      (let [publish database/publish!
            fail? (atom true)
            store (graph-store/open-store {:dir dir})]
        (with-redefs [database/publish! (fn [conn m]
                                          (if (compare-and-set! fail? true false)
                                            (throw (ex-info "once" {}))
                                            (publish conn m)))]
          (graph-store/enqueue! store (graph 'one)
                                {:full-sync? true :activity {:id "a1" :at "2026-12-24T00:00:00Z"}})
          (loop [n 0]
            (when (and (< n 600) (nil? (graph-store/store-error store)))
              (Thread/sleep 100)
              (recur (inc n))))
          (graph-store/enqueue! store (graph 'one) {:full-sync? true})
          (graph-store/release-store! store)))
      (reread dir (fn [store]
                    (is (= ["a1"] (map :id (graph-store/activities store))))
                    (is (nil? (graph-store/store-error store))))))))

(defn- rich-db
  "A db with every kind of node, note and declaration."
  []
  (let [db0 (db/transact (db/empty-db) host/host
                         [{:op :def-relation :relation "depends-on" :context "eng" :doc "Dep" :how :declared :by "jp"}
                          {:op :def-relation :relation "mentions" :context "eng" :doc "Mentions"}
                          {:op :def-relation :relation "rel" :context "eng" :doc "Rel"}
                          {:op :def-relation :relation "says" :context "eng" :doc "Says" :kind :datatype}
                          {:op :def-type :name "DocType" :spec {:kind :markdown} :context "eng"}
                          {:op :def-view :name "arch" :doc "View" :spec {:hierarchy "svc" :relations ["depends-on"]} :context "eng"}
                          {:op :def-plugin :name "audit" :spec {:doc (apply str (repeat 9000 "long "))} :context "eng"}
                          {:op :def-command :plugin "audit" :name "check" :spec {:doc "Check"} :context "eng"}
                          {:op :def-context :context "eng" :iri "https://example.org/eng/"}
                          {:op :def-store-link :prefix "ext" :iri "https://example.org/ext/" :context "eng"}
                          {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp" :at {:file "kimun/m.clj" :line 3}}
                          {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp" :at {:file "kimun/n.clj" :line 4} :reason "twice"}
                          {:op :assert :r "mentions" :a "docs/a.md" :b 'SvcOne :context "eng" :how :observed :by "r" :source {:path "docs/a.md"} :sources [{:path "docs/a.md"}]}
                          {:op :assert :r "mentions" :a "docs/a.md" :b 7 :context "eng" :how :observed :at {:file "docs/a.md" :line 2}}
                          {:op :assert :r "eng/rel" :a 'web :b {:anchor {:path "src/a.clj" :locator [:fn "f"]}}
                           :context "eng" :how :declared :by "jp" :at {:file "kimun/m.clj" :line 3}}
                          {:op :assert :r "eng/says" :a {:files "docs/*.md"} :b "text" :context "eng" :how :observed
                           :source {:path "docs/a.md"} :at {:file "docs/a.md" :line 1}}
                          {:op :assert :r "eng/says" :a {:generated {:path "out.md"}} :b {:literal "hola" :lang "es"}
                           :context "eng"}
                          {:op :bind-type :target 'web :type "DocType" :context "eng"}])
        p0 (first (:propositions db0))]
    (db/transact db0 host/host
                 [{:op :assert :r "depends-on" :a {:proposition (:id p0)} :b 'Core :replaces "old-1" :why "promoted" :context "eng"}
                  {:op :assert :r "eng/rel" :a {:proposition (:id p0)} :b [(symbol "x") (symbol "y")]
                   :replaces "old-2" :why "promoted" :context "eng"}])))

(deftest what-is-published-is-read-again-and-history-stays
  (with-dir
    (fn [dir]
      (let [db0 (rich-db)
            db1 (db/retract-source-files db0 ["docs/a.md"])
            ids (fn [v] (set (map first (database/q '[:find ?id :where [?p :prop/r _] [?p :prop/id ?id]] v))))
            watermark {:files {} :head "h"}]
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true :watermark watermark}))
        (let [conn (database/open {:storage-dir dir})
              t0 (:t (database/db conn))]
          (reread dir (fn [store]
                        (is (= db0 (graph-store/latest-db store)) "hydrated from disk")
                        (is (= db0 (core/stored-db store)))
                        (graph-store/enqueue! store db1 {})))
          (is (= (set (map :id (:propositions db1))) (ids (database/db conn))))
          (is (= (set (map :id (:propositions db0))) (ids (database/db conn t0))) "the publication before")
          (database/close! conn))
        (reread dir (fn [store]
                      (is (= db1 (graph-store/latest-db store)))
                      (is (= "h" (:head (graph-store/latest-watermark store)))
                          "a publication without a watermark keeps the one before")))))))

(deftest a-text-the-database-cannot-hold-is-read-back-the-same
  (with-dir
    (fn [dir]
      (let [long-text (str (apply str (repeat 3999 \a)) "😀" (apply str (repeat 6000 \ñ)))
            marked (str database/long-mark "not a stand-in")
            db0 (db/transact (graph) host/host
                             (vec (for [[a b] [['x long-text]
                                               ['y long-text]
                                               ['x marked]
                                               [(symbol long-text) "name"]
                                               ['z [(symbol long-text) long-text]]]]
                                    {:op :assert :r "rel" :a a :b b
                                     :at {:file "d.md" :line 1} :why long-text})))]
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (reread dir (fn [store]
                      (is (nil? (graph-store/store-error store)))
                      (is (= db0 (graph-store/latest-db store)))))))))

(deftest a-publication-without-db-builds-on-the-stored-one
  (with-dir
    (fn [dir]
      (let [db0 (rich-db)]
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (reread dir #(graph-store/enqueue! % nil {:activity {:id "a1" :at "2026-12-24T00:00:00Z"}}))
        (reread dir (fn [store]
                      (is (= db0 (graph-store/latest-db store)) "never on an empty db")
                      (is (= ["a1"] (map :id (graph-store/activities store))))))
        (reread dir #(graph-store/enqueue! % nil {:retract-sources ["docs/a.md"]}))
        (reread dir #(is (= (db/retract-source-files db0 ["docs/a.md"]) (graph-store/latest-db %))))))))
