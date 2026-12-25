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

(deftest a-declaration-does-not-query-while-loading
  (doseq [query [(str "(d-q " heads ")") "(q {})" "(terms)"]]
    (testing query
      (let [before (gq/open-databases)
            asking {:file "kimun/asks.clj" :text (str "(ns asks (:require [t]))\n" query "\n")}
            refused {:type :declare/query-at-load :file "kimun/asks.clj" :line 2}
            failure (fn [f] (try (f) nil (catch Exception e (select-keys (ex-data e) [:type :file :line]))))]
        (is (= refused (failure #(session/open {:sources [source asking]}))))
        (is (= refused (failure #(declare/read-project host/host [source asking]))))
        (is (= before (gq/open-databases)))))))

(def ^:private acting
  "A file whose command queries and declares when it runs, and whose helper is used by another."
  {:file "kimun/acts.clj"
   :text (str "(ns acts {:by \"ana\"} (:require [t]))\n"
              "(def-plugin p {})\n"
              "(def-command p heads {} (fn [_ _ _] (d-q " heads ")))\n"
              "(def-command p say {} (fn [[x] _ _] (t/r x b)))\n")})

(deftest what-a-handler-declares-is-said-in-its-own-session
  (let [sessions [(session/open {:sources [source acting]}) (session/open {:sources [source acting]})]
        [one other] sessions
        heads-of (fn [s] (set (session/dispatch! s "p" "heads" [] {} {})))]
    (try
      (session/dispatch! one "p" "say" ['c] {} {})
      (is (= [#{"a" "c"} #{"a"}] (mapv heads-of sessions)) "each queries its own, whatever they share")
      (is (= {:context "acts" :how :declared :by "ana" :at nil}
             (select-keys (peek (:propositions (:db (session/snapshot one)))) [:context :how :by :at])))
      (is (= 1 (count (:propositions (session/file-db one)))) "and the files do not say it")
      (session/reload! one {:sources [source acting]})
      (is (= #{"a"} (heads-of one)))
      (finally (run! session/close! sessions)))))
