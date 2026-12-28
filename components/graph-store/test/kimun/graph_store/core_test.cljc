(ns kimun.graph-store.core-test
  "A store takes publications and writes them after the call returns, in order."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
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

(def ^:private left-half-written
  "What a first load that was cut off leaves: a proposition, and no head."
  [{:db/id "r" :entity/id "term:ghost" :entity/kind :term :term/name "ghost" :rel/name "ghost"}
   {:entity/id "prop:ghost" :entity/kind :proposition :prop/id "ghost"
    :prop/r "r" :prop/a "r" :prop/b "r" :prop/seq 0}])

(defn- with-database
  "`(f conn)` over the database of `dir`."
  [dir f]
  (let [conn (database/open {:storage-dir dir})]
    (try (f conn)
         (finally (database/close! conn)))))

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
      (testing "a first load left half written"
        (with-database dir #(database/transact! % left-half-written))
        (is (nil? (reread dir graph-store/latest-db)))
        (reread dir #(graph-store/enqueue! % (graph 'one) {:full-sync? true}))
        (is (= (graph 'one) (reread dir core/stored-db)))
        (with-database dir
          (fn [conn]
            (is (empty? (database/q '[:find ?p :where [?p :prop/id "ghost"]] (database/db conn)))
                "what it left is taken out")))))))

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
          (is (= t0 (:t (database/head conn))))
          (reread dir (fn [store]
                        (is (= db0 (graph-store/latest-db store)) "hydrated from disk")
                        (is (= db0 (core/stored-db store)))
                        (graph-store/enqueue! store db1 {})))
          (is (= (set (map :id (:propositions db1))) (ids (database/db conn))))
          (is (= (set (map :id (:propositions db0))) (ids (database/db conn t0))) "the publication before")
          (is (= (inc t0) (:t (database/db conn)) (:t (database/head conn)))
              "a publication is one transaction, and the head is at it")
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

;; ---------------------------------------------------------------------------
;; The relation and the context are entities, and nothing is kept as EDN

(def ^:private iri "http://www.w3.org/2000/01/rdf-schema#Class")

(defn- crab-db
  "A db with what the attributes of a node, a relation and a context have to say:
   a term written as an IRI, literals that are not strings, collections, a
   relation and two contexts nobody declared, and every note of a proposition."
  []
  (let [db0 (db/transact
             (db/empty-db) host/host
             [{:op :def-context :context "eng" :iri "https://example.org/eng/" :at {:file "kimun/eng.clj" :line 1}}
              {:op :def-relation :relation "uses" :context "eng" :doc "A uses B" :kind :object
               :how :declared :by "jp" :at {:file "kimun/eng.clj" :line 2}}
              {:op :def-relation :relation "says" :context "eng" :doc "A says B"}
              {:op :def-relation :relation "plain" :doc "No context"}
              {:op :assert :r "eng/uses" :a {:term iri :iri true} :b 'api :context "eng" :at {:file "kimun/eng.clj" :line 3}}
              {:op :assert :r "eng/says" :a 'api :b 7 :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b 123456789012345678901234567890N :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b true :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b false :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b :a/keyword :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b "7" :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b [] :context "eng"}
              {:op :assert :r "eng/says" :a 'api :b ['web 7 true "text" ['web {:term iri :iri true}] 'web]
               :context "eng"}
              ;; a context nobody declared, with a declared relation and with a built-in one
              {:op :assert :r "eng/uses" :a 'web :b 'api :context "elsewhere"}
              {:op :assert :r "isa" :a 'web :b 'Service :context "nowhere"}
              {:op :assert :r "isa" :a 'web :b 'Service}
              ;; a relation is said something of
              {:op :assert :r "vocab.rdfs/subClassOf" :a 'eng/uses :b 'Relation :context "eng"}
              ;; read from two files, said again elsewhere
              {:op :assert :r "eng/says" :a 'doc :b "read" :context "eng" :how :observed :by "reader"
               :at {:file "docs/a.md" :line 4} :source {:path "docs/a.md"} :fingerprint "f1"}
              {:op :assert :r "eng/says" :a 'doc :b "read" :context "eng" :how :observed :by "reader"
               :at {:file "docs/b.md" :line 9} :source {:path "docs/b.md"}}
              {:op :assert :r "plain" :a 'doc :b 'web :how :proposed :why "it looks like it" :reason "seen"}
              {:op :assert :r "plain" :a 'doc :b 'web}
              ;; a file, a part of it, the file with an empty locator, and the file something was read from
              {:op :assert :r "plain" :a {:anchor {:path "docs/c.md"}} :b 'web}
              {:op :assert :r "plain" :a {:anchor {:path "docs/c.md" :locator [:heading "Uno"]}} :b 'web}
              {:op :assert :r "plain" :a {:anchor {:path "docs/a.md" :locator []}} :b 'web}
              {:op :assert :r "plain" :a {:files "docs/*.md"} :b {:generated {:path "out.md"}}}
              {:op :assert :r "eng/says" :a 'doc :b {:literal "hola" :lang "es"} :context "eng"}
              {:op :assert :r "eng/says" :a 'doc :b {:literal "2026-12-28" :datatype "xsd:date"} :context "eng"}])
        p0 (first (:propositions db0))]
    (db/transact db0 host/host
                 [{:op :assert :r "plain" :a {:proposition (:id p0)} :b 'web :replaces "old-1"}
                  {:op :assert :r "plain" :a 'doc :b 'web :replaces "old-2" :reason "again" :by "jp"
                   :at {:file "kimun/eng.clj" :line 30}}])))

(defn- published
  "`(f db)` over the database value of `dir`, once `value` is all it holds."
  [dir value f]
  (reread dir #(graph-store/enqueue! % value {:full-sync? true}))
  (let [conn (database/open {:storage-dir dir})]
    (try (f (database/db conn))
         (finally (database/close! conn)))))

(deftest nodes-relations-and-contexts-are-read-back-from-their-attributes
  (with-dir
    (fn [dir]
      (let [db0 (crab-db)]
        (published
         dir db0
         (fn [v]
           (testing "a proposition joins its relation and its context by ref"
             (is (= #{["A uses B" "eng"] ["A uses B" "elsewhere"]}
                    (set (database/q '[:find ?doc ?c
                                       :where [?p :prop/r ?r] [?r :rel/name "eng/uses"] [?r :rel/doc ?doc]
                                       [?p :prop/context ?ce] [?ce :context/name ?c]]
                                     v))))
             (is (= #{["https://example.org/eng/"]}
                    (set (database/q '[:find ?iri
                                       :where [?p :prop/context ?c] [?c :context/iri ?iri]]
                                     v)))
                 "a context nobody declared is an entity without more"))
           (testing "the relation is the entity of its term: what is said of it joins"
             (is (= #{["Relation"]}
                    (set (database/q '[:find ?b
                                       :where [?p :prop/r ?r] [?q :prop/a ?r] [?q :prop/b ?be] [?be :term/name ?b]]
                                     v)))))
           (testing "a relation nobody declared is an entity without more"
             (is (= 2 (database/q '[:find (count ?p) . :where [?r :rel/name "isa"] [?p :prop/r ?r]] v)))
             (is (empty? (database/q '[:find ?d :where [?r :rel/name "isa"] [?r :rel/doc ?d]] v))))
           (testing "what a node says is in its attributes"
             (is (= #{[iri]} (set (database/q '[:find ?n :where [?t :term/iri? true] [?t :term/name ?n]] v))))
             (is (= #{[7]} (set (database/q '[:find ?n :where [?l :literal/long ?n]] v))))
             (is (= #{[true] [false]} (set (database/q '[:find ?n :where [?l :literal/boolean ?n]] v))))
             (is (= [:web 7 true "text" :collection :web]
                    (->> (database/q '[:find ?i ?k ?name ?long ?bool ?text
                                       :where [?m :member/of ?c] [?m :member/seq ?i] [?m :member/node ?n]
                                       [?first :member/of ?c] [?first :member/seq 5]
                                       [?n :entity/kind ?k]
                                       [(get-else $ ?n :term/name "") ?name]
                                       [(get-else $ ?n :literal/long -1) ?long]
                                       [(get-else $ ?n :literal/boolean false) ?bool]
                                       [(get-else $ ?n :literal/lexical "") ?text]]
                                     v)
                         sort
                         (mapv (fn [[_ k term long bool text]]
                                 (cond (= :term k) (keyword term)
                                       (= :collection k) k
                                       (not= -1 long) long
                                       (seq text) text
                                       :else bool)))))))
           (testing "where it was read from"
             (is (= #{["docs/a.md" 0 "docs/a.md"] ["docs/a.md" 1 "docs/b.md"]}
                    (set (database/q '[:find ?first ?i ?path
                                       :where [?p :prop/source ?f] [?f :anchor/path ?first]
                                       [?s :sourcing/prop ?p] [?s :sourcing/seq ?i]
                                       [?s :sourcing/source ?e] [?e :anchor/path ?path]]
                                     v)))))
           (testing "relations and contexts are not kept as text"
             (is (not-any? #(re-find #"^\[\[:entry :(relations|contexts) " (first %))
                           (database/q '[:find ?t :where [_ :blob/text ?t]] v))))))
        (reread dir (fn [store]
                      (is (nil? (graph-store/store-error store)))
                      (is (= db0 (graph-store/latest-db store)))
                      (is (= db0 (core/stored-db store)))))))))

(deftest what-is-no-longer-said-is-not-read-back
  (with-dir
    (fn [dir]
      (let [db0 (crab-db)
            ;; the same file read again: another doc, another IRI, one relation less
            db1 (db/transact
                 (db/empty-db) host/host
                 [{:op :def-context :context "eng" :iri "https://example.org/other/"}
                  {:op :def-relation :relation "uses" :context "eng" :doc "A needs B" :by "ana"}
                  {:op :def-relation :relation "plain" :doc "No context"}
                  {:op :assert :r "eng/uses" :a 'web :b 'api :context "eng"}
                  {:op :assert :r "plain" :a 'doc :b 'web}])
            ;; one of the two files that said it says it no more
            db2 (db/retract-source-files db0 ["docs/b.md"])
            db3 (db/transact (db/empty-db) host/host [{:op :assert :r "isa" :a 'web :b 'Service}])]
        (is (some #(= [] (:also-at %)) (:propositions db2)) "the case of an empty :also-at")
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (doseq [value [db1 db0 db2 db3 db0]]
          (reread dir #(graph-store/enqueue! % value {:full-sync? true}))
          (reread dir (fn [store]
                        (is (nil? (graph-store/store-error store)))
                        (is (= value (graph-store/latest-db store))))))
        (published
         dir db3
         (fn [v]
           (is (empty? (database/q '[:find ?r :where [?r :rel/doc _]] v)))
           (is (empty? (database/q '[:find ?c :where [?c :context/iri _]] v)))
           (is (seq (database/q '[:find ?r :where [?r :rel/name "eng/uses"]] v))
               "the entity stays, as that of a node does")))))))

(defn- big-graph
  "A db of `n` propositions, each with a relation, a file and nodes of its own."
  [n]
  (db/transact
   (db/empty-db) host/host
   (into [{:op :def-context :context "eng" :iri "https://example.org/eng/"}]
         (mapcat (fn [i]
                   (let [r (str "r" i)]
                     [{:op :def-relation :relation r :context "eng" :doc (str "Relation " i)}
                      {:op :assert :r (str "eng/" r) :a (symbol (str "a" i)) :b [i (symbol (str "b" i))]
                       :context (str "c" (mod i 7)) :source {:path (str "f" (mod i 50) ".md")}}])))
         (range n))))

(deftest a-first-load-that-does-not-fit-in-a-transaction-is-written-by-phases
  (with-dir
    (fn [dir]
      (let [db0 (big-graph 2500)]
        (with-database dir
          (fn [conn]
            (let [t0 (:t (database/db conn))]
              (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
              (is (< (inc t0) (:t (database/db conn))) "several transactions")
              (is (= (:t (database/db conn)) (:t (database/head conn))) "the head moved in the last"))))
        (reread dir (fn [store]
                      (is (nil? (graph-store/store-error store)))
                      (is (= db0 (graph-store/latest-db store)))))))))

(deftest a-publication-the-database-wants-whole-is-loaded-again
  (with-dir
    (fn [dir]
      (let [db0 (rich-db)
            db1 (db/retract-source-files db0 ["docs/a.md"])
            publish database/publish!
            asked (atom [])]
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        ;; as the database answers one that does not fit in a transaction
        (with-redefs [database/publish! (fn [conn m]
                                          (swap! asked conj (select-keys m [:whole?]))
                                          (if (:whole? m)
                                            (publish conn m)
                                            (throw (ex-info "too big" {:type :database/needs-whole}))))]
          (reread dir #(graph-store/enqueue! % db1 {})))
        (is (= [{} {:whole? true}] @asked))
        (is (nil? (graph-store/publish-error dir "main")))
        (is (= db1 (reread dir core/stored-db)))
        (with-database dir
          (fn [conn]
            (is (= (set (map :id (:propositions db1)))
                   (set (map first (database/q '[:find ?id :where [?p :prop/id ?id]] (database/db conn)))))
                "nothing of what was there before is left")))
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (is (= db0 (reread dir core/stored-db)) "and the next one builds on it")))))

;; ---------------------------------------------------------------------------
;; What is taken out leaves no entity behind

(defn- without
  "`db` without the propositions of `ids`."
  [db ids]
  (let [kept (into [] (remove (comp (set ids) :id)) (:propositions db))]
    (assoc db :propositions kept :prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) kept))))

(defn- behind
  "What `v` holds of things that are no longer whole: names of propositions without
   their relation, and anchorings and sourcings without their proposition."
  [v]
  {:halves (set (database/q '[:find [?id ...] :where [?p :prop/id ?id] (not [?p :prop/r _])] v))
   :anchorings (set (database/q '[:find [?id ...] :where [?a :anchoring/id ?id] (not [?a :anchoring/prop _])] v))
   :sourcings (set (database/q '[:find [?id ...] :where [?s :sourcing/id ?id] (not [?s :sourcing/prop _])] v))})

(def ^:private nothing-behind {:halves #{} :anchorings #{} :sourcings #{}})

(deftest what-a-file-said-is-taken-out-whole
  (with-dir
    (fn [dir]
      (let [db0 (rich-db)
            db1 (db/retract-source-files db0 ["docs/a.md"])
            gone (remove (set (map :id (:propositions db1))) (map :id (:propositions db0)))]
        (is (seq gone))
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (with-database dir
          (fn [conn]
            (let [t0 (:t (database/db conn))]
              (is (= nothing-behind (behind (database/db conn))))
              (reread dir #(graph-store/enqueue! % db1 {}))
              (is (= (inc t0) (:t (database/db conn))) "in one transaction")
              (is (= nothing-behind (behind (database/db conn))))
              (is (empty? (database/q '[:find ?e :in $ [?id ...] :where [?e :prop/id ?id]]
                                      (database/db conn) gone))
                  "the entity of each is gone"))))
        (is (= db1 (reread dir core/stored-db)))))))

(deftest a-proposition-taken-out-that-another-one-names-stays-as-its-node
  (with-dir
    (fn [dir]
      (let [db0 (rich-db)
            named (:id (first (:propositions db0)))
            naming (for [p (:propositions db0) :when (= {:proposition named} (:a p))] (:id p))
            ;; the kernel lets a proposition name one that is not there
            db1 (without db0 [named])
            db2 (without db0 (cons named naming))
            node '[:find ?e ?kind :in $ ?id :where [?e :entity/id ?id] [?e :entity/kind ?kind]]
            refs '[:find [?id ...] :in $ ?node :where [?e :entity/id ?node] [?p :prop/a ?e] [?p :prop/id ?id]]]
        (is (= 2 (count naming)))
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (reread dir #(graph-store/enqueue! % db1 {:full-sync? true}))
        (is (nil? (graph-store/publish-error dir "main")))
        (is (= db1 (reread dir core/stored-db)) "the ones that name it still do")
        (with-database dir
          (fn [conn]
            (let [v (database/db conn)]
              (is (= nothing-behind (behind v)) "it is no longer a proposition")
              (is (= [:proposition] (map second (database/q node v (str "prop:" named)))) "it is a node")
              (is (= (set naming) (set (database/q refs v (str "prop:" named)))) "no ref was lost"))))
        (testing "said again, it is the same entity"
          (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
          (is (= db0 (reread dir core/stored-db))))
        (testing "taken out with the ones that named it, nothing of it stays"
          (reread dir #(graph-store/enqueue! % db2 {:full-sync? true}))
          (is (= db2 (reread dir core/stored-db)))
          (with-database dir
            (fn [conn]
              (is (= nothing-behind (behind (database/db conn))))
              (is (empty? (database/q node (database/db conn) (str "prop:" named)))))))
        (testing "a proposition can name one that never was"
          (let [db3 (db/transact (graph) host/host
                                 [{:op :assert :r "rel" :a {:proposition "never-said"} :b 'x}])]
            (reread dir #(graph-store/enqueue! % db3 {:full-sync? true}))
            (is (= db3 (reread dir core/stored-db)))
            (with-database dir #(is (= nothing-behind (behind (database/db %)))))))))))

(deftest what-the-attributes-cannot-say-is-not-written
  (with-dir
    (fn [dir]
      (let [db0 (graph 'one)
            odd (update-in (graph 'two) [:propositions 0] assoc :mood "happy")
            both (db/transact (graph) host/host
                              [{:op :assert :r "rel" :a {:term iri :iri true} :b 'x}
                               {:op :assert :r "rel" :a {:term iri} :b 'y}])
            twice (db/transact (graph) host/host
                               [{:op :assert :r "rel" :a {:anchor {:path "a.md" :locator []}} :b 'x}
                                {:op :assert :r "rel" :a 'y :b [{:anchor {:path "a.md"}}]}])]
        (reread dir #(graph-store/enqueue! % db0 {:full-sync? true}))
        (doseq [[value said]
                [[odd (str "the proposition " (:id (first (:propositions odd))) " cannot be stored as it is: "
                           "the database has no attribute for :mood \"happy\"")]
                 [both (str "of proposition " (:id (second (:propositions both))) ", which is one entity with "
                            "{:term \"" iri "\", :iri true} of proposition " (:id (first (:propositions both))))]
                 [twice (str "the node {:anchor {:path \"a.md\"}} of proposition "
                             (:id (second (:propositions twice))) ", which is one entity with")]]]
          (reread dir #(graph-store/enqueue! % value {:full-sync? true}))
          (is (str/includes? (str (graph-store/publish-error dir "main")) said))
          (is (re-find #"cannot be stored" (str (graph-store/publish-error dir "main"))))
          (is (= db0 (reread dir graph-store/latest-db)) "what was stored stays"))))))

(deftest a-database-of-an-earlier-schema-is-made-again-from-what-is-published
  (with-dir
    (fn [dir]
      (let [attr (fn [ident type & [unique]]
                   (cond-> {:db/ident ident :db/valueType type :db/cardinality :db.cardinality/one}
                     unique (assoc :db/unique :db.unique/identity)))
            old (database/open {:storage-dir dir
                                :schema [(attr :schema/key :db.type/string true)
                                         (attr :schema/version :db.type/long)
                                         (attr :prop/id :db.type/string true)
                                         (attr :prop/r :db.type/string)
                                         (attr :prop/extra-edn :db.type/string)]})]
        (database/transact! old [{:schema/key "version" :schema/version 1}
                                 {:prop/id "a" :prop/r "rel" :prop/extra-edn "{:set {:source {:path \"f.md\"}}}"}])
        (database/close! old)
        (reread dir (fn [store]
                      (is (nil? (graph-store/latest-db store)) "nothing is read from it")
                      (graph-store/enqueue! store (crab-db) {:full-sync? true})))
        (is (seq (fs/glob dir "kimun/main.unreadable-*")))
        (reread dir (fn [store]
                      (is (nil? (graph-store/store-error store)))
                      (is (= (crab-db) (graph-store/latest-db store)))))))))

(deftest a-database-that-cannot-be-read-is-set-aside-and-made-again
  (with-dir
    (fn [dir]
      ;; what an earlier version let in: written as EDN it is not read back
      (let [damaged (assoc-in (graph 'one) [:types "T"] {:name "T" :spec {:extra [(keyword "a}b")]}})]
        (reread dir #(graph-store/enqueue! % damaged {:full-sync? true :watermark {:files {} :head "h"}}))
        (reread dir (fn [store]
                      (is (nil? (graph-store/latest-db store)) "nothing is read from it")
                      (is (nil? (graph-store/latest-watermark store)))
                      (graph-store/enqueue! store (graph 'two) {:full-sync? true})))
        (reread dir #(is (= (graph 'two) (graph-store/latest-db %))))
        (is (= 1 (count (filter (fn [p] (re-find #"\.unreadable-\d+$" (str p)))
                                (fs/list-dir (fs/path dir "kimun"))))))))))
