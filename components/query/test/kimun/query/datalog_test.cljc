(ns kimun.query.datalog-test
  "The Datomic schema and the `db->tx-data` projection of
   `kimun.query.datalog`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.query.datalog :as datalog]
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
                        {:op :assert :r "depends-on" :a 'svc.api :b 'svc.auth :by "jp"}
                        {:op :assert :r "depends-on" :a 'svc.auth :b 'db.users :how :observed :by "reading deps.clj:4"}])]
    (is (= #{[:declared "jp"] [:observed "reading deps.clj:4"]}
           (into #{} (comp (filter :prop/id) (map (juxt :proposition/how :proposition/by)))
                 (datalog/db->tx-data h d))))
    (is (= :db.type/keyword (get-in datalog/kimun-schema [:proposition/how :db/valueType])))))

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
      (is (= {:entity/id "lit:\"plain\"" :entity/kind :literal :entity/label "plain"} (by-id "lit:\"plain\""))))))
