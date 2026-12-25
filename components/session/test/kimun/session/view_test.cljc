(ns kimun.session.view-test
  "The query view of a session: created by the first query, following the db the
   session sees and closed with it."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.declaration.interface :as declare]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.session.interface.session :as session]))

(def ^:private source
  {:file "kimun/t.clj"
   :text "(ns t)\n(relation r \"A relates B.\")\n(r a b)\n"})

(def ^:private heads
  "[:find [?n ...] :where [?p :prop/r \"t/r\"] [?p :prop/a ?a] [?a :term/name ?n]]")

(defn- names [s]
  (set (:value (session/eval! s (str "(d-q '" heads ")")))))

(def ^:private more
  [{:op :assert :r "t/r" :a 'c :b 'd :context "t"}])

(deftest a-view-appears-with-the-first-query-and-ends-with-the-session
  (let [before (gq/open-databases)
        s (session/open {:sources [source]})]
    (session/eval! s "(summary)")
    (is (= before (gq/open-databases)) "nothing has queried")
    (is (= #{"a"} (names s)))
    (is (= (inc before) (gq/open-databases)))
    (session/close! s)
    (session/close! s)
    (is (= before (gq/open-databases)))
    (is (= :database/closed
           (:type (try (names s) (catch Exception e (ex-data e))))))
    (is (= before (gq/open-databases)) "a closed session opens no other view")))

(deftest the-view-follows-the-db-the-session-sees
  (let [s (session/open {:sources [source]})]
    (try
      (is (= #{"a"} (names s)))
      (testing "what is transacted in the session"
        (session/transact! s more)
        (is (= #{"a" "c"} (names s))))
      (testing "a dry run queries its own view and leaves the session's alone"
        (let [what-if (db/transact (:db (session/snapshot s)) host/host
                                   [{:op :assert :r "t/r" :a 'e :b 'f :context "t"}])]
          (is (= #{"a" "c" "e"} (set (gq/with-db what-if #(% (read-string heads))))))
          (is (= #{"a" "c"} (names s)))))
      (testing "going back to what the sources say"
        (session/reload! s {:sources [source]})
        (is (= #{"a"} (names s))))
      (finally (session/close! s)))))

(def ^:private asking
  "A file that queries while it loads, and says what it saw."
  {:file "kimun/asks.clj"
   :text (str "(ns asks (:require [t]))\n"
              "(when (empty? (d-q " heads "))\n"
              "  (throw (ex-info \"saw nothing\" {})))\n")})

(deftest a-declaration-that-queries-while-loading
  (testing "in a session it sees what is loaded so far, over a view that ends with the load"
    (let [before (gq/open-databases)
          s (session/open {:sources [source asking]})]
      (is (empty? (:declaration-errors (session/snapshot s))))
      (is (= before (gq/open-databases)))
      (session/close! s)))
  (testing "read without a session (`declare read`) it sees nothing"
    (is (= :threw (try (declare/read-project host/host [source asking]) :read
                       (catch Exception _ :threw))))))
