(ns kimun.scxml.machine-test
  "Tests for `vocab.scxml` (SCXML terms as a declared Ring 1 vocabulary) and
   `kimun.scxml.machine`: reading a machine from propositions, its
   structural check, the pure evaluator `transition` (sldb `sets` and
   `terminal`), `on_delete` (`on-retract`), undo by `:replaces` and the check
   of a change of state. A machine is the lifecycle of a node: it is bound to
   the nodes of a class by `sh/targetClass` and holds their state in the
   property `sh/path` names. The fixture is the lifecycle of a generic
   lifecycle/Item over the concepts of lifecycle/ItemState
   (`item_lifecycle.clj`, next to this file)."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph-query.interface :as gq]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.scxml.interface :as sm]
            [kimun.scxml.machine :as machine]
            [kimun.session.interface.session :as session]))

(defn- with-queries
  "`opts` with the `:query-fn` of the Datalog over `d`."
  [d opts]
  (assoc opts :query-fn (fn [query & inputs]
                          (gq/with-db d #(apply % query inputs)))))

(defn- transition [d m subject event & [opts]]
  (sm/transition d m subject event (with-queries d opts)))

(defn- on-retract [d m subject & [opts]]
  (sm/on-retract d m subject (with-queries d opts)))

(defn- fixture-db
  "The db of the lifecycle fixture."
  []
  (let [s (session/open {:sources [{:file "kimun/lifecycle.clj"
                                    :text (slurp (io/resource "kimun/scxml/item_lifecycle.clj"))}]})]
    (:db (session/snapshot s))))

(def ^:private db0 (delay (fixture-db)))

(defn- status-prop
  "The standing `(lifecycle/state item …)` proposition of `d`."
  [d task]
  (first (filter #(and (= "lifecycle/state" (:r %)) (= {:term task} (:a %))) (sm/standing d))))

(defn- change-status
  "`d` with `(lifecycle/state item state)` written in `context` (default
   `lifecycle`) replacing `old` (append-only)."
  [d task state old & [context]]
  (db/transact d host/host [{:op :assert :r "lifecycle/state" :a {:term task} :b {:term state}
                             :context (or context "lifecycle") :replaces (:id old) :reason "test"}]))

(deftest the-scxml-vocabulary-loads-with-the-standard-names
  (let [d @db0
        rels (set (keys (:relations d)))]
    (doseq [local ["state" "final" "initial" "transition" "event" "cond" "target"
                   "assign" "location" "expr" "datamodel"]]
      (is (contains? rels (str "vocab.scxml/" local)) local))
    (is (= :object (get-in d [:relations "vocab.scxml/target" :kind])))
    (is (= :datatype (get-in d [:relations "vocab.scxml/cond" :kind])))
    (is (= "http://www.w3.org/2005/07/scxml#" machine/scxml-iri))
    (is (seq (db/q d {:r "vocab.rdf/type" :a "vocab.scxml/scxml" :exact true})))))

(deftest a-machine-is-read-from-its-propositions
  (let [d @db0
        m (machine/machine d "lifecycle/ItemLifecycle")]
    (is (= ["lifecycle/ItemLifecycle"] (sm/machine-ids d)))
    (is (= [m] (sm/machines d)))
    (is (= ["lifecycle/Item"] (:target-class m)) "bound to its nodes by sh/targetClass")
    (is (= ["lifecycle/state"] (:path m)) "their state property is sh/path")
    (is (= ["lifecycle/draft"] (:initial m)))
    (is (= ["datalog"] (:datamodel m)))
    (is (= ["lifecycle/draft" "lifecycle/active" "lifecycle/review"] (:states m)))
    (is (= ["lifecycle/closed"] (:finals m)))
    (is (= ["lifecycle/t-start" "lifecycle/t-retract-draft" "lifecycle/t-submit" "lifecycle/t-retract-active"
            "lifecycle/t-reject" "lifecycle/t-close"]
           (mapv :id (:transitions m)))
        "grouped by source state, in document order")
    (is (= {:id "lifecycle/t-close" :source "lifecycle/review" :event ["close"] :conds []
            :targets ["lifecycle/closed"]
            :assign [{:id "lifecycle/t-close-tags" :location ["lifecycle/tags"] :expr ["closed" "reviewed"]}]}
           (last (:transitions m))))
    (is (nil? (machine/machine d "lifecycle/Item")) "a term not typed scxml/scxml is no machine")
    (testing "the fixture is sound"
      (is (= [] (machine/check-machine m)))
      (is (= [] (sm/check-machines d)))
      (is (= [] (sm/check-changes d))))))

(deftest transition-evaluates-event-cond-and-sets
  (let [d @db0
        t (fn [subject event] (transition d "lifecycle/ItemLifecycle" subject event))]
    (testing "an allowed transition says what to write, with sldb's sets"
      (let [r (t "lifecycle/item-d" "start")]
        (is (= {:allowed? true :machine "lifecycle/ItemLifecycle" :subject "lifecycle/item-d" :event "start"
                :from "lifecycle/draft" :transition "lifecycle/t-start" :target "lifecycle/active"
                :final? false :state-relation "lifecycle/state"
                :replaces (:id (status-prop d "lifecycle/item-d"))
                :sets {"lifecycle/stage" "work"}
                :mutations [{:property "lifecycle/state" :node "lifecycle/item-d"
                             :values [{:term "lifecycle/active"}]
                             :replaces [(:id (status-prop d "lifecycle/item-d"))]}
                            {:property "lifecycle/stage" :node "lifecycle/item-d"
                             :values ["work"] :replaces []}]}
               r))
        (is (machine/targets? d "lifecycle/ItemLifecycle" "lifecycle/item-d")
            "item-d is a Part, a subclass of Item: a SHACL instance of the target class")))
    (testing "the mutations replace the standing values of each assigned property"
      (let [stage-a (first (db/q d {:r "lifecycle/stage" :a "lifecycle/item-a" :exact true}))
            r (t "lifecycle/item-a" "submit")]
        (is (= [{:property "lifecycle/state" :node "lifecycle/item-a" :values [{:term "lifecycle/review"}]
                 :replaces [(:id (status-prop d "lifecycle/item-a"))]}
                {:property "lifecycle/stage" :node "lifecycle/item-a" :values ["review code"]
                 :replaces [(:id stage-a)]}]
               (:mutations r)))))
    (testing "the machine applies only to the nodes of its target class"
      (is (= {:term "lifecycle/draft"} (:b (status-prop d "lifecycle/stranger")))
          "stranger holds a state of the machine in its state property")
      (is (false? (machine/targets? d "lifecycle/ItemLifecycle" "lifecycle/stranger")))
      (is (= {:not-target true} (sm/current-state d "lifecycle/ItemLifecycle" "lifecycle/stranger")))
      (is (= [false :not-target] ((juxt :allowed? :reason) (t "lifecycle/stranger" "start")))))
    (testing "the state is what the state property holds, even a value that is no state"
      (let [d' (db/transact d host/host [{:op :assert :r "lifecycle/state" :a {:term "lifecycle/item-b"}
                                          :b {:term "lifecycle/elsewhere"} :context "lifecycle"
                                          :replaces (:id (status-prop d "lifecycle/item-b")) :reason "test"}])]
        (is (= [false :not-a-state] ((juxt :allowed? :reason)
                                     (transition d' "lifecycle/ItemLifecycle" "lifecycle/item-b" "submit"))))
        (is (= [:not-a-state] (mapv :reason (sm/check-changes d'))))))
    (testing "the cond (Datalog, receiving ?subject) guards and {relation} fills from the subject"
      (let [r (t "lifecycle/item-a" "submit")]
        (is (:allowed? r))
        (is (= "lifecycle/review" (:target r)))
        (is (= {"lifecycle/stage" "review code"} (:sets r))))
      (is (= {:reason :blocked :blocked [{:transition "lifecycle/t-submit" :why :cond-false}]}
             (select-keys (t "lifecycle/item-b" "submit") [:reason :blocked]))
          "item-b has no check"))
    (testing "a final state takes no transition (sldb terminal)"
      (is (= [false :final] ((juxt :allowed? :reason) (t "lifecycle/item-c" "start"))))
      (is (= [false :final] ((juxt :allowed? :reason) (on-retract d "lifecycle/ItemLifecycle" "lifecycle/item-c")))))
    (testing "an event no transition of the state takes"
      (is (= [false :no-transition] ((juxt :allowed? :reason) (t "lifecycle/item-d" "close"))))
      (is (= [false :no-transition] ((juxt :allowed? :reason) (t "lifecycle/item-d" nil)))
          "no eventless transition from draft"))
    (testing "a node of the class with no state"
      (let [d' (db/transact d host/host [{:op :assert :r "vocab.rdf/type" :a {:term "lifecycle/nobody"}
                                          :b {:term "lifecycle/Item"} :context "lifecycle"}])]
        (is (= [false :no-state] ((juxt :allowed? :reason)
                                  (transition d' "lifecycle/ItemLifecycle" "lifecycle/nobody" "start"))))))
    (testing "an unknown machine raises"
      (is (= :scxml/unknown-machine
             (try (transition d "lifecycle/Nope" "lifecycle/item-a" "start") nil
                  (catch Exception e (:type (ex-data e)))))))))

(deftest a-conforms-cond-asks-the-shacl-results-of-the-subject
  (let [d @db0
        m (update (machine/machine d "lifecycle/ItemLifecycle") :transitions
                  (fn [ts] (mapv #(if (#{"lifecycle/t-start" "lifecycle/t-retract-draft"} (:id %)) (assoc % :conds ["conforms"]) %) ts)))
        result (fn [focus severity shape] {:focus focus :severity severity :source-shape shape})
        with (fn [& rs] {:shape-results (fn [] rs)})
        start (fn [& opts] (apply transition d m "lifecycle/item-d" "start" opts))
        why (fn [r] (is (= [false :blocked] ((juxt :allowed? :reason) r))) (get-in r [:blocked 0 :why]))]
    (is (= [] (machine/check-machine m)) "it is a sound cond")
    (testing "no violation of the subject: taken"
      (is (:allowed? (start (with))))
      (is (:allowed? (start (with (result "lifecycle/item-a" "sh:Violation" "S")
                                  (result "lifecycle/item-d" "sh:Warning" "S")
                                  (result "lifecycle/item-d" "sh:Info" "S"))))
          "another focus, a Warning and an Info do not block"))
    (testing "its violations block and name the shapes"
      (is (= {:nonconforming ["A" "B"]}
             (why (start (with (result "lifecycle/item-d" "sh:Violation" "B")
                               (result "lifecycle/item-d" "sh:Violation" "A")
                               (result "lifecycle/item-d" "sh:Violation" "B")))))))
    (testing "without a judgement it never passes"
      (is (contains? (why (start)) :cond-error))
      (is (= {:cond-error "cond failed: no engine"}
             (why (start {:shape-results (fn [] (throw (ex-info "no engine" {})))})))))
    (testing "the results are asked only when a guarded transition is tried"
      (is (:allowed? (transition d m "lifecycle/item-a" "submit"
                                    {:shape-results (fn [] (throw (ex-info "asked" {})))}))))
    (testing "on-retract takes them too"
      (is (contains? (why (on-retract d m "lifecycle/item-d")) :cond-error))
      (is (:allowed? (on-retract d m "lifecycle/item-d" (with)))))))

(deftest on-delete-is-the-closing-transition-of-a-retraction
  (let [d @db0
        r (on-retract d "lifecycle/ItemLifecycle" "lifecycle/item-a")]
    (is (= machine/retract-event (:event r)))
    (is (= [true "lifecycle/t-retract-active" "lifecycle/closed" true]
           ((juxt :allowed? :transition :target :final?) r)))))

(deftest event-descriptors-follow-scxml
  (let [m (-> (machine/machine @db0 "lifecycle/ItemLifecycle")
              (update :transitions (fn [ts] (mapv #(if (= "lifecycle/t-start" (:id %)) (assoc % :event ["error" "go.*"]) %) ts))))
        t (fn [e] (:transition (transition @db0 m "lifecycle/item-d" e)))]
    (is (= "lifecycle/t-start" (t "error")))
    (is (= "lifecycle/t-start" (t "error.execution")) "a descriptor matches by whole tokens")
    (is (nil? (t "errors")))
    (is (= "lifecycle/t-start" (t "go.now")) "a trailing .* is ignored")
    (is (= "lifecycle/t-retract-draft" (t "retract")))))

(deftest undo-replaces-and-check-change
  (let [d0 @db0
        p0 (status-prop d0 "lifecycle/item-d")
        d1 (change-status d0 "lifecycle/item-d" "lifecycle/active" p0)
        p1 (status-prop d1 "lifecycle/item-d")]
    (testing "a change along a declared transition is valid"
      (is (= {:valid? true :kind :transition :transitions ["lifecycle/t-start"]}
             (select-keys (sm/check-change d1 p1) [:valid? :kind :transitions])))
      (is (= [] (sm/check-changes d1)))
      (is (= "lifecycle/active" (:state (sm/current-state d1 "lifecycle/ItemLifecycle" "lifecycle/item-d")))
          "the replaced proposition no longer holds the state"))
    (testing "undo says to restore the previous state by :replaces, keeping history"
      (let [u (sm/undo d1 "lifecycle/ItemLifecycle" "lifecycle/item-d")]
        (is (= {:allowed? true :from "lifecycle/active" :target "lifecycle/draft"
                :replaces (:id p1) :state-relation "lifecycle/state"}
               (select-keys u [:allowed? :from :target :replaces :state-relation])))
        ;; written in another context: the same (status task-d draft) in the
        ;; same context would be p0 again (content-addressed) and only add to
        ;; its :also-at (open question in the report)
        (let [d2 (change-status d1 "lifecycle/item-d" "lifecycle/draft" p1 "lifecycle.undo")
              p2 (status-prop d2 "lifecycle/item-d")]
          (is (= {:valid? true :kind :undo} (select-keys (sm/check-change d2 p2) [:valid? :kind])))
          (is (= 3 (count (filter #(= {:term "lifecycle/item-d"} (:a %)) (db/q d2 {:r "lifecycle/state"}))))
              "nothing was deleted")
          (is (= [] (sm/check-changes d2)))))
      (is (= [false :nothing-to-undo]
             ((juxt :allowed? :reason) (sm/undo d0 "lifecycle/ItemLifecycle" "lifecycle/item-d")))))
    (testing "a change with no transition, or out of a final state, is invalid"
      (let [d3 (change-status d0 "lifecycle/item-d" "lifecycle/closed" p0)
            p3 (status-prop d3 "lifecycle/item-d")]
        (is (= {:valid? true :kind :transition :transitions ["lifecycle/t-retract-draft"]}
               (select-keys (sm/check-change d3 p3) [:valid? :kind :transitions]))))
      (let [d4 (change-status d0 "lifecycle/item-d" "lifecycle/review" p0)
            p4 (status-prop d4 "lifecycle/item-d")]
        (is (= [false :no-transition] ((juxt :valid? :reason) (sm/check-change d4 p4))))
        (is (= [:no-transition] (mapv :reason (sm/check-changes d4)))))
      (let [pc (status-prop d0 "lifecycle/item-c")
            d5 (change-status d0 "lifecycle/item-c" "lifecycle/active" pc)
            p5 (status-prop d5 "lifecycle/item-c")]
        (is (= [false :final] ((juxt :valid? :reason) (sm/check-change d5 p5))))))
    (testing "two standing states of one subject are ambiguous"
      (let [d6 (db/transact d0 host/host [{:op :assert :r "lifecycle/state" :a {:term "lifecycle/item-d"}
                                           :b {:term "lifecycle/active"} :context "lifecycle"}])]
        (is (= [false :ambiguous-state]
               ((juxt :allowed? :reason) (transition d6 "lifecycle/ItemLifecycle" "lifecycle/item-d" "start"))))
        (is (= [{:subject "lifecycle/item-d" :reason :ambiguous-state}]
               (mapv #(select-keys % [:subject :reason]) (sm/check-changes d6))))))))

(deftest check-machine-reports-unsound-machines
  (let [m (machine/machine @db0 "lifecycle/ItemLifecycle")
        codes (fn [m] (set (map :code (machine/check-machine m))))]
    (is (contains? (codes (update m :transitions conj
                                  {:id "x" :source "lifecycle/closed" :event ["reopen"] :conds []
                                   :targets ["lifecycle/active"] :assign []}))
                   :scxml/final-has-transition)
        "a final state accepts no outgoing transition")
    (testing "a machine must be bound to its nodes"
      (is (contains? (codes (assoc m :target-class [])) :scxml/no-target-class))
      (is (contains? (codes (assoc m :target-class ["a/A" "a/B"])) :scxml/many-target-classes))
      (is (contains? (codes (assoc m :path [])) :scxml/no-path))
      (is (contains? (codes (assoc m :path ["a/p" "a/q"])) :scxml/many-paths))
      (is (= {:unbound true} (sm/current-state @db0 (assoc m :path []) "lifecycle/item-a")))
      (is (= :unbound (:reason (transition @db0 (assoc m :target-class []) "lifecycle/item-a" "submit")))))
    (testing "two machines bound to one class and property"
      (let [d (db/transact @db0 host/host
                           [{:op :assert :r "vocab.rdf/type" :a {:term "lifecycle/Twin"} :b {:term "vocab.scxml/scxml"} :context "lifecycle"}
                            {:op :assert :r "vocab.sh/targetClass" :a {:term "lifecycle/Twin"} :b {:term "lifecycle/Item"} :context "lifecycle"}
                            {:op :assert :r "vocab.sh/path" :a {:term "lifecycle/Twin"} :b {:term "lifecycle/state"} :context "lifecycle"}])]
        (is (= [{:code :scxml/shared-binding :machines ["lifecycle/ItemLifecycle" "lifecycle/Twin"]}]
               (->> (sm/check-machines d)
                    (filter #(= :scxml/shared-binding (:code %)))
                    (mapv #(select-keys % [:code :machines])))))))
    (is (contains? (codes (assoc m :initial [])) :scxml/no-initial))
    (is (contains? (codes (assoc m :initial ["lifecycle/elsewhere"])) :scxml/initial-not-a-state))
    (is (contains? (codes (assoc m :datamodel ["ecmascript"])) :scxml/unsupported-datamodel))
    (let [bad (fn [f] (codes (update m :transitions (fn [ts] (mapv #(if (= "lifecycle/t-start" (:id %)) (f %) %) ts)))))]
      (is (contains? (bad #(assoc % :targets ["lifecycle/nowhere"])) :scxml/unknown-target))
      (is (contains? (bad #(assoc % :targets ["lifecycle/active" "lifecycle/closed"])) :scxml/many-targets))
      (is (contains? (bad #(assoc % :conds ["(not edn"])) :scxml/bad-cond))
      (is (contains? (bad #(assoc % :conds ["\"a string\""])) :scxml/bad-cond))
      (is (contains? (bad #(assoc % :event ["retract"])) :scxml/retract-not-closing)
          "on_delete must close on a final state")
      (is (contains? (bad #(assoc % :assign [{:id "a" :location [] :expr ["v"]}])) :scxml/assign-location))
      (is (contains? (bad #(assoc % :assign [{:id "a" :location ["lifecycle/tags"] :expr []}])) :scxml/assign-without-expr)))
    (testing "a cond that fails to read blocks its transition in the evaluator"
      (let [m2 (update m :transitions (fn [ts] (mapv #(if (= "lifecycle/t-start" (:id %)) (assoc % :conds ["(not edn"]) %) ts)))
            r (transition @db0 m2 "lifecycle/item-d" "start")]
        (is (= :blocked (:reason r)))
        (is (contains? (get-in r [:blocked 0 :why]) :cond-error))))
    (testing "an unfillable {relation} blocks its transition, as sldb effects_of"
      (let [m3 (update m :transitions (fn [ts] (mapv #(if (= "lifecycle/t-start" (:id %))
                                                        (assoc-in % [:assign 0 :expr] ["for {lifecycle/kind}"]) %) ts)))
            r (transition @db0 m3 "lifecycle/item-d" "start")]
        (is (= [{:transition "lifecycle/t-start" :why {:unfilled "lifecycle/kind"}}] (:blocked r)))))))
