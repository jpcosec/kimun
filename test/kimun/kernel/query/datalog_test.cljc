(ns kimun.kernel.query.datalog-test
  "Unit tests for pure Ring 0 `kimun.kernel.query.datalog`: Datomic schema,
   `db->tx-data` / `db->datoms` projections, Datalog queries (joins, `:in`,
   predicates, `not`, fixpoint recursive rules, all `:find` shapes), and `pull`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.kernel.query.datalog :as datalog]
            [kimun.graph.interface.db :as db]))

(def h host/host)

(def sample-db
  (db/transact (db/empty-db) h
               [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                {:op :def-type :name "Service" :spec {:kind :code :has-docstring? true}}
                {:op :assert :r "depends-on" :a 'svc.api :b 'svc.auth :at {:file "deps.clj" :line 3}}
                {:op :assert :r "depends-on" :a 'svc.auth :b 'db.users :at {:file "deps.clj" :line 4}}
                {:op :assert :r "depends-on" :a 'svc.api :b {:anchor {:path "docs/arch.md" :locator [["API"]]}} :at {:file "deps.clj" :line 5}}
                {:op :bind-type :target 'svc.api :type "Service" :at {:file "deps.clj" :line 6}}
                {:op :def-plugin :name "graph" :spec {:doc "Graph queries"}}
                {:op :def-command :plugin "graph" :name "cycles" :spec {:doc "Detect cycles"}}]))

(deftest schema-and-tx-data-projection
  (testing "schema defines identity keys, refs, and cardinalities without nils"
    (is (= :db.unique/identity (get-in datalog/kimun-schema [:entity/id :db/unique])))
    (is (= :db.type/ref (get-in datalog/kimun-schema [:prop/a :db/valueType])))
    (is (= :db.cardinality/many (get-in datalog/kimun-schema [:entity/types :db/cardinality]))))
  (testing "tx-data emits nodes before propositions and omits nil values"
    (let [tx (datalog/db->tx-data h sample-db)
          nil-vals (for [m tx [k v] m :when (nil? v)] [m k])
          first-prop-idx (first (keep-indexed (fn [i m] (when (:prop/id m) i)) tx))
          term-idxs (keep-indexed (fn [i m] (when (:term/name m) i)) tx)]
      (is (empty? nil-vals))
      (is (every? #(< % first-prop-idx) term-idxs))
      (is (some #(= {:entity/id "term:svc.api"
                     :entity/kind :term
                     :entity/types ["Service"]
                     :entity/label "svc.api"
                     :term/name "svc.api"
                     :term/ancestor ["svc"]}
                    %)
                tx)))))

(deftest propositions-say-how-they-are-known-and-by-whom
  (let [d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                        {:op :assert :r "depends-on" :a 'svc.api :b 'svc.auth :at {:file "deps.clj" :line 3} :by "jp"}
                        {:op :assert :r "depends-on" :a 'svc.auth :b 'db.users :at {:file "deps.clj" :line 4}
                         :how :observed :by "reading deps.clj:4"}])
        datoms (datalog/db->datoms h d)]
    (testing "a Datalog query filters what was observed, and says who observed it"
      (is (= #{["svc.auth" "reading deps.clj:4"]}
             (datalog/q '[:find ?al ?by
                          :where
                          [?p :proposition/how :observed]
                          [?p :proposition/by ?by]
                          [?p :prop/a ?a]
                          [?a :term/name ?al]]
                        datoms))))
    (testing "an op without :how is declared, by its author"
      (is (= #{[:declared "jp"]}
             (datalog/q '[:find ?how ?by
                          :where
                          [?p :prop/a-id "term:svc.api"]
                          [?p :proposition/how ?how]
                          [?p :proposition/by ?by]]
                        datoms))))
    (is (= :db.type/keyword (get-in datalog/kimun-schema [:proposition/how :db/valueType])))))

(deftest datalog-joins-predicates-not-rules-and-find-modes
  (let [datoms (datalog/db->datoms h sample-db)]
    (testing "relation find + ref joins"
      (is (= #{["svc.api" "svc.auth"] ["svc.auth" "db.users"]}
             (datalog/q '[:find ?al ?bl
                          :where
                          [?p :prop/r "depends-on"]
                          [?p :prop/a ?a]
                          [?a :term/name ?al]
                          [?p :prop/b ?b]
                          [?b :term/name ?bl]]
                        datoms))))
    (testing "collection, tuple, and scalar find modes + :in binding"
      (is (= #{"svc.api" "svc.auth"}
             (set (datalog/q '[:find [?lbl ...]
                               :in $ ?rel
                               :where
                               [?p :prop/r ?rel]
                               [?p :prop/a ?a]
                               [?a :entity/label ?lbl]]
                             datoms "depends-on"))))
      (is (= "svc.api"
             (datalog/q '[:find ?name .
                          :where
                          [?e :entity/types "Service"]
                          [?e :term/name ?name]]
                        datoms)))
      (is (= ["Graph queries"]
             (datalog/q '[:find [?doc]
                          :where
                          [?e :plugin/name "graph"]
                          [?e :plugin/doc ?doc]]
                        datoms))))
    (testing "predicates and (not ...) negation"
      (is (= #{["svc.auth"] ["db.users"] ["Service"]}
             (datalog/q '[:find ?t
                          :where
                          [?e :term/name ?t]
                          (not [?e :entity/types _])]
                        datoms)))
      (is (= #{["svc.auth" 8]}
             (datalog/q '[:find ?t ?len
                          :where
                          [?e :term/name ?t]
                          [(str/includes? ?t "auth")]
                          [(count ?t) ?len]]
                        datoms))))
    (testing "fixpoint recursive rules with seeded bound variables"
      (let [rules '[[(reach ?x ?y)
                     [?p :prop/r "depends-on"]
                     [?p :prop/a ?x]
                     [?p :prop/b ?y]]
                    [(reach ?x ?y)
                     [?p :prop/r "depends-on"]
                     [?p :prop/a ?x]
                     [?p :prop/b ?z]
                     (reach ?z ?y)]]]
        (is (= #{["svc.api" "svc.auth"] ["svc.api" "db.users"]}
               (datalog/q '[:find ?from ?to
                            :in $ %
                            :where
                            [?a :term/name "svc.api"]
                            (reach ?a ?b)
                            [?a :term/name ?from]
                            [?b :term/name ?to]]
                          datoms rules)))
        (testing "db/q takes map patterns; datalog/datalog-q takes Datalog queries"
          (is (= 3 (count (db/q sample-db {:r "depends-on"}))))
          (is (= #{["svc.api"]} (datalog/datalog-q sample-db '[:find ?n :where [?e :entity/types "Service"] [?e :term/name ?n]]))))))))

(deftest pull-by-eid-and-lookup-ref
  (let [datoms (datalog/db->datoms h sample-db)
        pulled (datalog/pull datoms '[*] [:entity/id "term:svc.api"])]
    (is (= "term:svc.api" (:entity/id pulled)))
    (is (= :term (:entity/kind pulled)))
    (is (= ["Service"] (:entity/types pulled)))
    (is (= ["svc"] (:term/ancestor pulled)))
    (is (= {:anchor/path "docs/arch.md"}
           (datalog/db-pull sample-db '[:anchor/path] "anchor:docs/arch.md:[[\"API\"]]")))))

(deftest typed-literals-carry-their-datatype-and-language
  (let [d (db/transact (db/empty-db) h
                       [{:op :def-relation :relation "nace" :doc "A nace en B."}
                        {:op :def-relation :relation "nombre" :doc "A se llama B."}
                        {:op :assert :r "nace" :a 'ana :b {:literal "2026-11-30" :datatype "xsd:date"}}
                        {:op :assert :r "nace" :a 'bea :b {:literal "2026-11-30T10:00:00Z" :datatype "xsd:dateTime"}}
                        {:op :assert :r "nombre" :a 'ana :b {:literal "creadora" :lang "es"}}
                        {:op :assert :r "nombre" :a 'bea :b {:literal "maker" :lang "en"}}
                        {:op :assert :r "nombre" :a 'luz :b "plain"}])
        tx (datalog/db->tx-data d)
        by-id (into {} (map (juxt :entity/id identity)) tx)]
    (testing "schema: three string attributes"
      (doseq [a [:literal/lexical :literal/datatype :literal/lang]]
        (is (= :db.type/string (get-in datalog/kimun-schema [a :db/valueType])))))
    (testing "the entity of a typed literal: its form is the label"
      (is (= {:entity/id "lit:\"2026-11-30\"^^xsd:date" :entity/kind :literal :entity/label "2026-11-30"
              :literal/lexical "2026-11-30" :literal/datatype "xsd:date"}
             (by-id "lit:\"2026-11-30\"^^xsd:date")))
      (is (= {:entity/id "lit:\"creadora\"@es" :entity/kind :literal :entity/label "creadora"
              :literal/lexical "creadora" :literal/lang "es"}
             (by-id "lit:\"creadora\"@es"))))
    (testing "an untyped scalar keeps its entity as before"
      (is (= {:entity/id "lit:\"plain\"" :entity/kind :literal :entity/label "plain"} (by-id "lit:\"plain\""))))
    (testing "Datalog by datatype and by language"
      (is (= #{["ana" "2026-11-30"]}
             (datalog/datalog-q d '[:find ?a ?v :where
                                    [?p :prop/b ?b] [?b :literal/datatype "xsd:date"]
                                    [?b :literal/lexical ?v] [?p :prop/a ?ae] [?ae :term/name ?a]])))
      (is (= #{["ana" "creadora"]}
             (datalog/datalog-q d '[:find ?a ?v :in $ ?lang :where
                                    [?b :literal/lang ?lang] [?b :literal/lexical ?v]
                                    [?p :prop/b ?b] [?p :prop/a ?ae] [?ae :term/name ?a]]
                                "es")))
      (is (= #{["xsd:date"] ["xsd:dateTime"]}
             (datalog/datalog-q d '[:find ?t :where [_ :literal/datatype ?t]]))))))

(defn- random-step
  "One random edit of `d` drawn from `rnd`: assert, re-assert at a new place,
   retract a source file, retract by author, bind a type, add a subclass edge,
   or declare a relation or plugin. Returns `[db-after retract-sources]`."
  [^java.util.Random rnd d step]
  (let [terms ['svc.api 'svc.auth 'db.users 'db.orders 'ui.web 'ui.cli]
        pick (fn [xs] (nth xs (.nextInt rnd (count xs))))
        file (str "f" (.nextInt rnd 4) ".clj")]
    (case (.nextInt rnd 8)
      0 [(db/transact d h [{:op :assert :r "depends-on" :a (pick terms) :b (pick terms)
                            :at {:file file :line step} :how :observed :by (str "reading " file)}]) nil]
      1 [(db/transact d h [{:op :assert :r "depends-on" :a (pick terms) :b (pick terms)
                            :at {:file file :line step}}]) nil]
      2 [(db/retract-source-files d [file]) [file]]
      3 [(db/transact d h [{:op :retract-by :by-prefix (str "reading " file)}]) nil]
      4 [(db/transact d h [{:op :bind-type :target (pick terms) :type (pick ["Service" "Store"])
                            :at {:file file :line step}}]) nil]
      5 [(db/transact d h [{:op :assert :r "rdfs/subClassOf" :a (pick terms) :b (pick terms)
                            :at {:file file :line step}}]) nil]
      6 [(db/transact d h [{:op :def-relation :relation (str "rel-" step) :doc (str "v" step)}]) nil]
      7 [(db/transact d h [{:op :def-plugin :name (str "pl-" (.nextInt rnd 2)) :spec {:doc (str "v" step)}}]) nil])))

(deftest incremental-indexes-equal-a-full-rebuild
  (let [base (db/transact (db/empty-db) h
                          [{:op :def-relation :relation "depends-on" :doc "A depends on B"}
                           {:op :def-relation :relation "rdfs/subClassOf" :doc "subclass"}
                           {:op :def-type :name "Service" :spec {:kind :code :has-docstring? true}}
                           {:op :def-type :name "Store" :spec {:kind :code :has-docstring? true}}])]
    (testing "a random walk of 400 edits keeps the incremental indexes equal to db-indexes"
      (doseq [seed [7 42 1234]]
        (let [rnd (java.util.Random. seed)]
          (loop [step 0
                 d base
                 idx (datalog/db-indexes base)]
            (when (< step 400)
              (let [[d' rs] (random-step rnd d step)
                    idx' (datalog/apply-delta-to-indexes idx d d' rs nil)]
                (if (= idx' (datalog/db-indexes d'))
                  (recur (inc step) d' idx')
                  (is false (str "seed " seed " diverged at step " step)))))))))
    (testing "without db-after, the delta is rebuilt from the retracted sources"
      (let [d1 (db/transact base h [{:op :assert :r "depends-on" :a 'a :b 'b :at {:file "x.clj" :line 1}
                                     :how :observed :by "reading x.clj"}
                                    {:op :assert :r "depends-on" :a 'b :b 'c :at {:file "y.clj" :line 1}}])
            idx1 (datalog/db-indexes d1)]
        (is (= (datalog/db-indexes (db/retract-source-files d1 ["x.clj"]))
               (datalog/apply-delta-to-indexes idx1 d1 nil ["x.clj"] nil)))))
    (testing "an identical db returns the same index value"
      (let [idx (datalog/db-indexes base)]
        (is (identical? idx (datalog/apply-delta-to-indexes idx base base nil nil)))))))

(deftest find-aggregates-follow-datomic
  ;; `(f ?x)` in :find: grouped by the plain variables, over the distinct tuples of
  ;; every variable named; with no match, no row (scalar nil), as Datomic.
  (let [ds [["a" :prop/r "x"] ["b" :prop/r "x"] ["c" :prop/r "y"]
            ["a" :n 1] ["b" :n 2] ["c" :n 2]]]
    (is (= 3 (datalog/q '[:find (count ?p) . :where [?p :prop/r _]] ds)))
    (is (= #{["x" 2] ["y" 1]} (datalog/q '[:find ?r (count ?p) :where [?p :prop/r ?r]] ds)))
    (is (= #{[3 1 2 2]} (datalog/q '[:find (sum ?n) (min ?n) (max ?n) (count-distinct ?n) :where [?p :n ?n]] ds)))
    (is (= #{[5 3]} (datalog/q '[:find (sum ?n) (count ?p) :where [?p :n ?n]] ds))
        "the bag is the distinct tuples of every named variable")
    (is (= #{["x" #{1 2}] ["y" #{2}]}
           (datalog/q '[:find ?r (distinct ?n) :where [?p :prop/r ?r] [?p :n ?n]] ds)))
    (is (nil? (datalog/q '[:find (count ?p) . :where [?p :prop/r "none"]] ds)))
    (is (= #{} (datalog/q '[:find ?r (count ?p) :where [?p :prop/r "none"] [?p :prop/r ?r]] ds)))
    (is (= ["a" "b"] (datalog/q '[:find [?p ...] :where [?p :prop/r "x"]] ds)))))
