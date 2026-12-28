(ns kimun.graph.storable-test
  "A value that could not be read back from the store is refused where it is declared."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]))

(defn- said
  "The ex-data of declaring `v` in the spec of a type, or `:ok`."
  [v]
  (try (db/transact (db/empty-db) host/host
                    [{:op :def-type :name "t" :spec {:kind :string :extra v} :at {:file "kimun/a.clj" :line 7}}])
       :ok
       (catch clojure.lang.ExceptionInfo e
         (assoc (ex-data e) :message (ex-message e)))))

(deftest what-is-not-read-back-is-refused-with-its-place
  (doseq [bad [(keyword "a b") (symbol "a b") (symbol "123") (keyword "") #"a+" identity (atom 1)
               {:k [(keyword "a b")]} [{(symbol "x y") 1}] #{(keyword "a}")}]]
    (testing (pr-str bad)
      (let [d (said bad)]
        (is (= :declare/unstorable-value (:type d)))
        (is (= ["kimun/a.clj" 7] [(:file d) (:line d)]))
        (is (string? (:value d)))
        (is (re-find #"^kimun/a.clj:7: the value " (str (:message d))))))))

(deftest what-is-read-back-is-kept
  (doseq [good [nil false "a b" 1 1.5 ##NaN ##Inf 1/3 10N 1.5M \a \space \newline :a/b 'x
                #inst "2026-01-01" #uuid "00000000-0000-0000-0000-000000000000"
                {:k [1 '(f ?x) #{:y}]}]]
    (testing (pr-str good)
      (is (= :ok (said good))))))

(deftest a-proposition-with-such-a-node-is-refused
  (is (thrown-with-msg?
       clojure.lang.ExceptionInfo #"cannot be stored"
       (db/transact (db/empty-db) host/host
                    [{:op :def-relation :relation "rel" :doc "Rel"}
                     {:op :assert :r "rel" :a "x" :b (keyword "con espacio")}]))))
