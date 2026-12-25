(ns kimun.action.hooks-test
  "Tests for `kimun.kernel.action.hooks` (Acción, first cut) over a pure kernel
   db: `select` by trigger, the condition gate (no `:when` runs, an empty
   `:when` skips without running the code), the scope gate, bad results, the
   origin of what a hook calculates (`:calculated`, `:by` of the hook and its
   author), the `Executor` port, `guard-write!` and the `:def-hook` op itself;
   second cut: `on-support` (`:anchor-changed` once per moved or loose node),
   `:when` with `?subject`, `:observe` (anchored values with their fingerprint)
   and `:propose` (proposals, `proposals`, `acceptance`, `dismissal`,
   `proposal-form`)."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.action.hooks :as hooks]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.action.executor :as exec]
            [kimun.graph-query.interface :as gq]))

(defn- answering-over
  "The `:query-fn` of the Datalog over `d`."
  [d]
  (fn [query & inputs]
    (gq/with-db d #(apply % query inputs))))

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
    (is (= #{["h"]} (gq/with-db d (fn [query] (query '[:find ?n :where [?e :hook/name ?n]]))))
        "Lmdbstore gets :hook/name")
    (testing "an invalid spec or a blank doc is action/invalid-hook"
      (doseq [bad [{:on #{:after}} {:on #{}} {:effect :notify} {:scope :write-outside}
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
                                {:execute (answering calls {:propositions []}) :query-fn (answering-over d)}))]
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

(deftest on-support-fires-anchor-changed-hooks-once-per-moved-or-loose-node
  (let [d (sample-db (hook-op "b-mira" {:on #{:anchor-changed}})
                     (hook-op "a-mira" {:on #{:anchor-changed :manual}})
                     (hook-op "manual" {}))
        calls (atom [])
        opts {:execute (fn [hook ctx]
                         (swap! calls conj [(:name hook) (:event ctx) (:subject ctx) (:certainty ctx)])
                         {:propositions [['explica (symbol (:subject ctx)) (name (:certainty ctx))]]})}
        res (hooks/on-support d {"Z" :loose "A" :firm "M" :moved} opts)]
    (is (= [["a-mira" :anchor-changed "M" :moved] ["b-mira" :anchor-changed "M" :moved]
            ["a-mira" :anchor-changed "Z" :loose] ["b-mira" :anchor-changed "Z" :loose]]
           @calls)
        "a firm node fires nothing; nodes by reference, hooks by name; the manual one never")
    (is (= [["M" :moved :calculated] ["M" :moved :calculated] ["Z" :loose :calculated] ["Z" :loose :calculated]]
           (mapv (juxt :subject :certainty :status) res)))
    (is (= {:r "demo/explica" :a {:term "M"} :b "moved" :context "demo" :how :calculated
            :by "hook a-mira (declared by sin autor)"}
           (first (:propositions (first res)))))
    (is (= [] (hooks/on-support (sample-db (hook-op "manual" {})) {"M" :moved} opts)) "no :anchor-changed hooks")
    (is (= [] (hooks/on-support d {"A" :firm} opts)) "nothing moved")
    (is (= [] (hooks/on-support d {} opts)))))

(deftest the-condition-receives-the-subject-when-it-declares-it
  (let [d (sample-db (hook-op "sujeto" {:when '[:find ?p :in $ ?subject
                                                 :where [?t :term/name ?subject] [?p :prop/a ?t]]})
                     (hook-op "mapa" {:when '{:find [?p] :in [$ ?subject]
                                              :where [[?t :term/name ?subject] [?p :prop/b ?t]]}})
                     (hook-op "sin-in" {:when '[:find ?p :where [?p :prop/r "demo/explica"]]}))
        run (fn [n subject] (:status (hooks/run! d (get-in d [:hooks n]) {:type :manual :subject subject}
                                                 {:execute (fn [_ _] {}) :query-fn (answering-over d)})))]
    (is (hooks/takes-subject? '[:find ?p :in $ ?subject :where [?p :prop/r ?subject]]))
    (is (not (hooks/takes-subject? '[:find ?p :where [?p :prop/r "x"]])))
    (is (= :calculated (run "sujeto" "a")) "a is the :a of (explica a b)")
    (is (= :skipped (run "sujeto" "b")))
    (is (= :skipped (run "sujeto" nil)))
    (is (= :calculated (run "mapa" "b")) "a map query with :in [$ ?subject] too")
    (is (= :skipped (run "mapa" "a")))
    (is (= :calculated (run "sin-in" "cualquiera")) "without :in, as in the first cut")))

(deftest an-observe-hook-observes-and-anchors-with-the-fingerprint
  (let [d (sample-db (hook-op "observa" {:effect :observe} "jp"))
        h (get-in d [:hooks "observa"])
        anchor {:anchor {:path "doc.md" :locator [["Doc"] {:type :paragraph :n 1}]}}
        seen (atom [])
        fp (fn [node] (swap! seen conj node) (when (= "doc.md" (get-in node [:anchor :path])) "h-parrafo"))
        run (fn [result] (hooks/run! d h {:type :manual} {:execute (fn [_ _] result) :fingerprint fp}))
        res (run {:observed [{:r 'explica :a 'cuenta :value anchor}
                             {:r "otra/r" :a 'cuenta :value 3}]})
        by "hook observa (declared by jp)"]
    (is (= :observed (:status res)))
    (is (= [{:r "demo/explica" :a {:term "cuenta"} :b anchor :context "demo" :how :observed :by by
             :fingerprint "h-parrafo"}
            {:r "otra/r" :a {:term "cuenta"} :b 3 :context "demo" :how :observed :by by}]
           (:propositions res))
        "an anchored value is the endpoint (at ...) with its fingerprint; a scalar has none")
    (is (= [anchor] @seen) "only the anchored value is fingerprinted")
    (testing "into the db the fingerprint stays beside the observed proposition"
      (let [d-with-otra (db/transact d host/host [{:op :def-relation :relation "r" :doc "Otra R." :context "otra"}])
            d' (db/transact d-with-otra host/host (hooks/session-ops [res]))
            p (first (filter #(= :observed (:how %)) (:propositions d')))]
        (is (= ["h-parrafo" by nil] [(:fingerprint p) (:by p) (:at p)]))))
    (let [err-of (fn [result] (:type (ex-data (try (run result) nil (catch Exception e e)))))]
      (is (= :action/bad-result (err-of {:observed [{:r 'explica :a 'x :value {:anchor {:path "no.md" :locator []}}}]}))
          "an anchor that does not resolve has no fingerprint")
      (is (= :action/bad-result (err-of {:observed "x"})))
      (is (= :action/bad-result (err-of {:observed [{:r 'explica :a 'x}]})))
      (is (= :action/out-of-scope (err-of {:propositions [['explica 'a 'b]]})) "observing is not calculating")
      (is (= :action/out-of-scope (err-of {:reject "no"}))))
    (testing "observe and propose may only calculate: :write-inside is action/out-of-scope"
      (doseq [e [:observe :propose]]
        (is (= :action/out-of-scope
               (:type (ex-data (try (sample-db (hook-op "x" {:effect e :scope :write-inside})) nil (catch Exception e e)))))
            (pr-str e))))))

(deftest a-propose-hook-leaves-proposals-a-person-accepts-or-dismisses
  (let [d (sample-db (hook-op "propone" {:effect :propose} "jp"))
        h (get-in d [:hooks "propone"])
        run (fn [result] (hooks/run! d h {:type :manual} {:execute (fn [_ _] result) :host host/host}))
        res (run {:propositions [['explica 'x 'y] ['explica 'x "texto"]] :why "x se parece a y"})
        by "hook propone (declared by jp)"
        [p1 p2] (:propositions res)]
    (is (= [:proposed "x se parece a y"] [(:status res) (:why res)]))
    (is (= {:r "demo/explica" :a {:term "x"} :b {:term "y"} :context "demo" :how :proposed :by by
            :why "x se parece a y" :id (db/proposition-id host/host {:r "demo/explica" :a {:term "x"} :b {:term "y"} :context "demo"})}
           p1)
        "the proposal id is the one the db gives the proposition")
    (let [d' (db/transact d host/host (hooks/session-ops [res]))]
      (is (= [(:id p1) (:id p2)] (mapv :id (:propositions res))))
      (is (= [{:id (:id p1) :r "demo/explica" :a {:term "x"} :b {:term "y"} :context "demo" :by by :why "x se parece a y"}
              {:id (:id p2) :r "demo/explica" :a {:term "x"} :b "texto" :context "demo" :by by :why "x se parece a y"}]
             (hooks/proposals d')))
      (is (= "(explica x y)" (hooks/proposal-form p1)) "the relation by its name in the context")
      (is (= "(explica x \"texto\")" (hooks/proposal-form p2)))
      (is (= "(otra/r (at \"doc.md\" [\"Doc\"]) 3)"
             (hooks/proposal-form {:r "otra/r" :a {:anchor {:path "doc.md" :locator [["Doc"]]}} :b 3 :context "demo"})))
      (is (= "(nace #lang/es \"creadora\" #xsd/date \"2026-11-30\")"
             (hooks/proposal-form {:r "demo/nace" :a {:literal "creadora" :lang "es"}
                                   :b {:literal "2026-11-30" :datatype "xsd:date"} :context "demo"}))
          "a typed literal is written back with its tag")
      (testing "dismissing leaves the fact on top; nothing is deleted"
        (let [d2 (db/transact d' host/host [(hooks/dismissal (:id p1) "no se parecen" "ana")])
              fact (last (:propositions d2))]
          (is (= [(:id p2)] (mapv :id (hooks/proposals d2))))
          (is (= {:r "action/dismissed" :a {:proposition (:id p1)} :b "no se parecen" :how :calculated :by "ana"}
                 (select-keys fact [:r :a :b :how :by])))
          (is (some #(= (:id p1) (:id %)) (:propositions d2)) "the dismissed proposal is still there, :proposed")
          (testing "accepting closes the other"
            (let [d3 (db/transact d2 host/host [(hooks/acceptance (:id p2) "ana")])]
              (is (= [] (hooks/proposals d3)))
              (is (= :action/unknown-proposal
                     (:type (ex-data (try (hooks/proposal d3 (:id p2)) nil (catch Exception e e))))))))))
      (is (= :action/no-reason (:type (ex-data (try (hooks/dismissal (:id p1) " " "ana") nil (catch Exception e e)))))))
    (let [err-of (fn [result] (:type (ex-data (try (run result) nil (catch Exception e e)))))]
      (is (= :action/bad-result (err-of {:propositions [['explica 'x 'y]]})) "a proposal says why")
      (is (= :action/out-of-scope (err-of {:observed []})))
      (is (= {:status :proposed :propositions [] :hook "propone" :effect :propose :by by} (run {}))))))
