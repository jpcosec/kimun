(ns kimun.kernel.action.hooks-test
  "Tests for `kimun.kernel.action.hooks` (Acción, first cut) over a pure kernel
   db: `select` by trigger, the condition gate (no `:when` runs, an empty
   `:when` skips without running the code), the scope gate, bad results, the
   origin of what a hook calculates (`:calculated`, `:by` of the hook and its
   author), the `Executor` port, `guard-write!` and the `:def-hook` op itself."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.kernel.action.hooks :as hooks]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.default :as host]
            [kimun.kernel.ports.exec :as exec]
            [kimun.kernel.query.datalog :as datalog]))

(defn- hook-op
  "A `:def-hook` op named `n` with `spec` merged over a manual calculate hook."
  [n spec & [by]]
  {:op :def-hook :name n :doc (str "Hook " n ".") :context "demo"
   :at {:file "kimun/demo.clj" :line 1} :by by
   :spec (merge {:on #{:manual} :effect :calculate :scope :calculate :run (fn [_] {})} spec)})

(defn- sample-db
  "A db with relation `demo/explica`, one proposition and `ops`."
  [& ops]
  (db/transact (db/empty-db) host/host
               (into [{:op :def-relation :relation "explica" :doc "A explica B." :context "demo"}
                      {:op :assert :r "demo/explica" :a {:term "a"} :b {:term "b"} :context "demo"}]
                     ops)))

(defn- answering
  "An executor that records each call into `calls` and answers `result`."
  [calls result]
  (fn [hook ctx] (swap! calls conj [(:name hook) ctx]) result))

(deftest def-hook-is-stored-without-its-code
  (let [d (sample-db (hook-op "h" {:when '[:find ?p :where [?p :prop/r "demo/explica"]]} "jp"))
        [h] (db/hooks d)]
    (is (= {:name "h" :doc "Hook h." :context "demo" :how :declared :by "jp"
            :spec {:on #{:manual} :effect :calculate :scope :calculate
                   :when '[:find ?p :where [?p :prop/r "demo/explica"]]}}
           (dissoc h :at)))
    (is (= #{["h"]} (datalog/datalog-q d '[:find ?n :where [?e :hook/name ?n]]))
        "Datalevin gets :hook/name")
    (testing "an invalid spec or a blank doc is action/invalid-hook"
      (doseq [bad [{:on #{:after}} {:on #{}} {:effect :observe} {:scope :write-outside}
                   {:when "x"} {:run nil} {:extra 1}]]
        (is (= :action/invalid-hook
               (:type (ex-data (try (sample-db (hook-op "x" bad)) nil (catch Exception e e)))))
            (pr-str bad)))
      (is (= :action/invalid-hook
             (:type (ex-data (try (sample-db (assoc (hook-op "x" {}) :doc " ")) nil (catch Exception e e)))))))))

(deftest select-takes-the-hooks-fired-by-the-event
  (let [d (sample-db (hook-op "b" {:on #{:manual :before-write}})
                     (hook-op "a" {:on #{:before-write} :effect :reject})
                     (hook-op "c" {}))]
    (is (= ["a" "b"] (mapv :name (hooks/select d :before-write))) "sorted by name")
    (is (= ["b" "c"] (mapv :name (hooks/select d {:type :manual}))))
    (is (= [] (hooks/select (sample-db) :manual)))))

(deftest the-condition-gate
  (let [d (sample-db (hook-op "always" {})
                     (hook-op "yes" {:when '[:find ?p :where [?p :prop/r "demo/explica"]]})
                     (hook-op "no" {:when '[:find ?p :where [?p :prop/r "nada"]]}))
        calls (atom [])
        run (fn [n] (hooks/run! d (get-in d [:hooks n]) {:type :manual :subject "s"}
                                {:execute (answering calls {:propositions []})}))]
    (is (= :calculated (:status (run "always"))) "no :when: it always runs")
    (is (= :calculated (:status (run "yes"))))
    (is (= {:status :skipped :reason :condition-false :hook "no" :effect :calculate
            :by "hook no (declared by sin autor)"}
           (run "no")))
    (is (= ["always" "yes"] (mapv first @calls)) "a false condition does not run the code")
    (is (= {:event :manual :subject "s" :db-summary (db/summary d)} (second (first @calls))))
    (testing "a hook not fired by the event is action/not-triggered"
      (is (= :action/not-triggered
             (:type (ex-data (try (hooks/run! d (get-in d [:hooks "always"]) {:type :before-write} {:execute (answering calls nil)})
                                  nil (catch Exception e e)))))))))

(deftest what-a-hook-calculates-is-calculated-with-its-origin
  (let [d (sample-db (hook-op "cuenta" {} "jp"))
        res (hooks/run! d (get-in d [:hooks "cuenta"]) {:type :manual}
                        {:execute (fn [_ _] {:propositions [['explica 'x "lit"] ["otra/r" {:term "y"} 3]]})})]
    (is (= :calculated (:status res)))
    (is (= "hook cuenta (declared by jp)" (:by res)))
    (is (= [{:r "demo/explica" :a {:term "x"} :b "lit" :context "demo" :how :calculated :by "hook cuenta (declared by jp)"}
            {:r "otra/r" :a {:term "y"} :b 3 :context "demo" :how :calculated :by "hook cuenta (declared by jp)"}]
           (:propositions res))
        "a bare relation of the hook's context resolves to it; nothing is :declared")))

(defrecord Fixed [result]
  exec/Executor
  (execute [_ _ _] result))

(deftest the-executor-port-and-its-failures
  (let [d (sample-db (hook-op "h" {}))
        h (get-in d [:hooks "h"])]
    (is (= :calculated (:status (hooks/run! d h {:type :manual} {:execute (->Fixed {:propositions []})}))))
    (is (= :action/failed
           (:type (ex-data (try (hooks/run! d h {:type :manual} {:execute (fn [_ _] (throw (Exception. "boom")))})
                                nil (catch Exception e e)))))
        "what the code throws is action/failed")))

(deftest the-scope-gate-and-bad-results
  (let [d (sample-db (hook-op "calc" {})
                     (hook-op "inside" {:scope :write-inside})
                     (hook-op "rej" {:effect :reject}))
        err-of (fn [n result]
                 (:type (ex-data (try (hooks/run! d (get-in d [:hooks n]) {:type :manual} {:execute (fn [_ _] result)})
                                      nil (catch Exception e e)))))]
    (testing "out of scope"
      (is (= :action/out-of-scope (err-of "calc" {:reject "no"})) "a :calculate hook may not reject")
      (is (= :action/out-of-scope (err-of "calc" {:write {:path "x"}})) "nor write with scope :calculate"))
    (testing "bad results"
      (is (= :action/bad-result (err-of "inside" {:write {:path "x"}})) "writing is not in this cut")
      (doseq [r ["text" [1 2] {:other 1} {:propositions "x"} {:propositions [[1 2]]}
                 {:propositions [["r" (Object.) "b"]]}]]
        (is (= :action/bad-result (err-of "calc" r)) (pr-str r)))
      (is (= :action/bad-result (err-of "rej" {:reject ""})))
      (is (= :action/bad-result (err-of "rej" {:propositions [['explica 'a 'b]]}))))
    (testing "a :reject hook rejects or passes"
      (is (= {:status :rejected :rejected true :reason "no" :hook "rej" :effect :reject
              :by "hook rej (declared by sin autor)"}
             (hooks/run! d (get-in d [:hooks "rej"]) {:type :manual} {:execute (fn [_ _] {:reject "no"})})))
      (is (= :passed (:status (hooks/run! d (get-in d [:hooks "rej"]) {:type :manual} {:execute (fn [_ _] nil)}))))
      (is (= :passed (:status (hooks/run! d (get-in d [:hooks "rej"]) {:type :manual} {:execute (fn [_ _] {})})))))))

(deftest guard-write-runs-the-before-write-hooks-in-name-order
  (let [d (sample-db (hook-op "b-rechaza" {:on #{:before-write} :effect :reject})
                     (hook-op "a-pasa" {:on #{:before-write} :effect :reject}))
        calls (atom [])
        exec-fn (fn [hook ctx]
                  (swap! calls conj [(:name hook) (:subject ctx) (:text ctx)])
                  (when (= "b-rechaza" (:name hook)) {:reject "no se escribe"}))
        e (try (hooks/guard-write! d "doc.md" "texto" {:execute exec-fn}) nil (catch Exception e e))]
    (is (= :action/rejected (:type (ex-data e))))
    (is (= {:hook "b-rechaza" :reason "no se escribe" :subject "doc.md"} (dissoc (ex-data e) :type)))
    (is (= [["a-pasa" "doc.md" "texto"] ["b-rechaza" "doc.md" "texto"]] @calls))
    (is (= [] (hooks/guard-write! (sample-db) "doc.md" "texto" {:execute exec-fn})) "no hooks: nothing runs")))
