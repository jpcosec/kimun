(ns kimun.lib.scxml.machine-test
  "Tests for `vocab.scxml` (SCXML terms as a declared Ring 1 vocabulary) and
   `kimun.lib.scxml.machine`: reading a machine from propositions, its
   structural check, the pure evaluator `transition` (sldb `sets` and
   `terminal`), `on_delete` (`on-retract`), undo by `:replaces` and the check
   of a change of state. The fixture is the lifecycle of desk/Task over the
   concepts of desk/TaskStatus (`task_lifecycle.clj`, next to this file)."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.default :as host]
            [kimun.lib.scxml.machine :as sm]
            [kimun.lib.session.session :as session]))

(defn- fixture-db
  "The db of kimun/desk.clj plus the lifecycle fixture."
  []
  (let [s (session/open {:sources [{:file "kimun/desk.clj" :text (slurp "kimun/desk.clj")}
                                   {:file "kimun/lifecycle.clj"
                                    :text (slurp (io/resource "kimun/lib/scxml/task_lifecycle.clj"))}]})]
    (:db (session/snapshot s))))

(def ^:private db0 (delay (fixture-db)))

(defn- status-prop
  "The standing `(desk/status task …)` proposition of `d`."
  [d task]
  (first (filter #(and (= "desk/status" (:r %)) (= {:term task} (:a %))) (sm/standing d))))

(defn- change-status
  "`d` with `(desk/status task state)` written in `context` (default
   `desk.lifecycle`) replacing `old` (append-only)."
  [d task state old & [context]]
  (db/transact d host/host [{:op :assert :r "desk/status" :a {:term task} :b {:term state}
                             :context (or context "desk.lifecycle") :replaces (:id old) :reason "test"}]))

(deftest the-scxml-vocabulary-loads-with-the-standard-names
  (let [d @db0
        rels (set (keys (:relations d)))]
    (doseq [local ["state" "final" "initial" "transition" "event" "cond" "target"
                   "assign" "location" "expr" "datamodel"]]
      (is (contains? rels (str "vocab.scxml/" local)) local))
    (is (= :object (get-in d [:relations "vocab.scxml/target" :kind])))
    (is (= :datatype (get-in d [:relations "vocab.scxml/cond" :kind])))
    (is (= "http://www.w3.org/2005/07/scxml#" sm/scxml-iri))
    (is (seq (db/q d {:r "vocab.rdf/type" :a "vocab.scxml/scxml" :exact true})))))

(deftest a-machine-is-read-from-its-propositions
  (let [d @db0
        m (sm/machine d "desk/TaskLifecycle")]
    (is (= ["desk/TaskLifecycle"] (sm/machine-ids d)))
    (is (= [m] (sm/machines d)))
    (is (= ["desk/status-draft"] (:initial m)))
    (is (= ["datalog"] (:datamodel m)))
    (is (= ["desk/status-draft" "desk/status-active" "desk/status-ready-for-testing"] (:states m)))
    (is (= ["desk/status-closed"] (:finals m)))
    (is (= ["desk/t-start" "desk/t-retract-draft" "desk/t-submit" "desk/t-retract-active"
            "desk/t-reject" "desk/t-close"]
           (mapv :id (:transitions m)))
        "grouped by source state, in document order")
    (is (= {:id "desk/t-close" :source "desk/status-ready-for-testing" :event ["close"] :conds []
            :targets ["desk/status-closed"]
            :assign [{:id "desk/t-close-tags" :location ["desk/tags"] :expr ["closed" "reviewed"]}]}
           (last (:transitions m))))
    (is (nil? (sm/machine d "desk/Task")) "a term not typed scxml/scxml is no machine")
    (testing "the fixture is sound"
      (is (= [] (sm/check-machine m)))
      (is (= [] (sm/check-machines d)))
      (is (= [] (sm/check-changes d))))))

(deftest transition-evaluates-event-cond-and-sets
  (let [d @db0
        t (fn [subject event] (sm/transition d "desk/TaskLifecycle" subject event))]
    (testing "an allowed transition says what to write, with sldb's sets"
      (let [r (t "desk/task-d" "start")]
        (is (= {:allowed? true :machine "desk/TaskLifecycle" :subject "desk/task-d" :event "start"
                :from "desk/status-draft" :transition "desk/t-start" :target "desk/status-active"
                :final? false :state-relation "desk/status"
                :replaces (:id (status-prop d "desk/task-d"))
                :sets {"desk/current-node" "work"}}
               r))))
    (testing "the cond (Datalog, receiving ?subject) guards and {relation} fills from the subject"
      (let [r (t "desk/task-a" "submit")]
        (is (:allowed? r))
        (is (= "desk/status-ready-for-testing" (:target r)))
        (is (= {"desk/current-node" "testing task.code"} (:sets r))))
      (is (= {:reason :blocked :blocked [{:transition "desk/t-submit" :why :cond-false}]}
             (select-keys (t "desk/task-b" "submit") [:reason :blocked]))
          "task-b has no validation item"))
    (testing "a final state takes no transition (sldb terminal)"
      (is (= [false :final] ((juxt :allowed? :reason) (t "desk/task-c" "start"))))
      (is (= [false :final] ((juxt :allowed? :reason) (sm/on-retract d "desk/TaskLifecycle" "desk/task-c")))))
    (testing "an event no transition of the state takes"
      (is (= [false :no-transition] ((juxt :allowed? :reason) (t "desk/task-d" "close"))))
      (is (= [false :no-transition] ((juxt :allowed? :reason) (t "desk/task-d" nil)))
          "no eventless transition from draft"))
    (testing "a subject with no state"
      (is (= [false :no-state] ((juxt :allowed? :reason) (t "desk/nobody" "start")))))
    (testing "an unknown machine raises"
      (is (= :scxml/unknown-machine
             (try (sm/transition d "desk/Nope" "desk/task-a" "start") nil
                  (catch Exception e (:type (ex-data e)))))))))

(deftest on-delete-is-the-closing-transition-of-a-retraction
  (let [d @db0
        r (sm/on-retract d "desk/TaskLifecycle" "desk/task-a")]
    (is (= sm/retract-event (:event r)))
    (is (= [true "desk/t-retract-active" "desk/status-closed" true]
           ((juxt :allowed? :transition :target :final?) r)))))

(deftest event-descriptors-follow-scxml
  (let [m (-> (sm/machine @db0 "desk/TaskLifecycle")
              (update :transitions (fn [ts] (mapv #(if (= "desk/t-start" (:id %)) (assoc % :event ["error" "go.*"]) %) ts))))
        t (fn [e] (:transition (sm/transition @db0 m "desk/task-d" e)))]
    (is (= "desk/t-start" (t "error")))
    (is (= "desk/t-start" (t "error.execution")) "a descriptor matches by whole tokens")
    (is (nil? (t "errors")))
    (is (= "desk/t-start" (t "go.now")) "a trailing .* is ignored")
    (is (= "desk/t-retract-draft" (t "retract")))))

(deftest undo-replaces-and-check-change
  (let [d0 @db0
        p0 (status-prop d0 "desk/task-d")
        d1 (change-status d0 "desk/task-d" "desk/status-active" p0)
        p1 (status-prop d1 "desk/task-d")]
    (testing "a change along a declared transition is valid"
      (is (= {:valid? true :kind :transition :transitions ["desk/t-start"]}
             (select-keys (sm/check-change d1 p1) [:valid? :kind :transitions])))
      (is (= [] (sm/check-changes d1)))
      (is (= "desk/status-active" (:state (sm/current-state d1 "desk/TaskLifecycle" "desk/task-d")))
          "the replaced proposition no longer holds the state"))
    (testing "undo says to restore the previous state by :replaces, keeping history"
      (let [u (sm/undo d1 "desk/TaskLifecycle" "desk/task-d")]
        (is (= {:allowed? true :from "desk/status-active" :target "desk/status-draft"
                :replaces (:id p1) :state-relation "desk/status"}
               (select-keys u [:allowed? :from :target :replaces :state-relation])))
        ;; written in another context: the same (status task-d draft) in the
        ;; same context would be p0 again (content-addressed) and only add to
        ;; its :also-at (open question in the report)
        (let [d2 (change-status d1 "desk/task-d" "desk/status-draft" p1 "desk.lifecycle.undo")
              p2 (status-prop d2 "desk/task-d")]
          (is (= {:valid? true :kind :undo} (select-keys (sm/check-change d2 p2) [:valid? :kind])))
          (is (= 3 (count (filter #(= {:term "desk/task-d"} (:a %)) (db/q d2 {:r "desk/status"}))))
              "nothing was deleted")
          (is (= [] (sm/check-changes d2)))))
      (is (= [false :nothing-to-undo]
             ((juxt :allowed? :reason) (sm/undo d0 "desk/TaskLifecycle" "desk/task-d")))))
    (testing "a change with no transition, or out of a final state, is invalid"
      (let [d3 (change-status d0 "desk/task-d" "desk/status-closed" p0)
            p3 (status-prop d3 "desk/task-d")]
        (is (= {:valid? true :kind :transition :transitions ["desk/t-retract-draft"]}
               (select-keys (sm/check-change d3 p3) [:valid? :kind :transitions]))))
      (let [d4 (change-status d0 "desk/task-d" "desk/status-ready-for-testing" p0)
            p4 (status-prop d4 "desk/task-d")]
        (is (= [false :no-transition] ((juxt :valid? :reason) (sm/check-change d4 p4))))
        (is (= [:no-transition] (mapv :reason (sm/check-changes d4)))))
      (let [pc (status-prop d0 "desk/task-c")
            d5 (change-status d0 "desk/task-c" "desk/status-active" pc)
            p5 (status-prop d5 "desk/task-c")]
        (is (= [false :final] ((juxt :valid? :reason) (sm/check-change d5 p5))))))
    (testing "two standing states of one subject are ambiguous"
      (let [d6 (db/transact d0 host/host [{:op :assert :r "desk/status" :a {:term "desk/task-d"}
                                           :b {:term "desk/status-active"} :context "desk.lifecycle"}])]
        (is (= [false :ambiguous-state]
               ((juxt :allowed? :reason) (sm/transition d6 "desk/TaskLifecycle" "desk/task-d" "start"))))
        (is (= [{:subject "desk/task-d" :reason :ambiguous-state}]
               (mapv #(select-keys % [:subject :reason]) (sm/check-changes d6))))))))

(deftest check-machine-reports-unsound-machines
  (let [m (sm/machine @db0 "desk/TaskLifecycle")
        codes (fn [m] (set (map :code (sm/check-machine m))))]
    (is (contains? (codes (update m :transitions conj
                                  {:id "x" :source "desk/status-closed" :event ["reopen"] :conds []
                                   :targets ["desk/status-active"] :assign []}))
                   :scxml/final-has-transition)
        "a final state accepts no outgoing transition")
    (is (contains? (codes (assoc m :initial [])) :scxml/no-initial))
    (is (contains? (codes (assoc m :initial ["desk/elsewhere"])) :scxml/initial-not-a-state))
    (is (contains? (codes (assoc m :datamodel ["ecmascript"])) :scxml/unsupported-datamodel))
    (let [bad (fn [f] (codes (update m :transitions (fn [ts] (mapv #(if (= "desk/t-start" (:id %)) (f %) %) ts)))))]
      (is (contains? (bad #(assoc % :targets ["desk/nowhere"])) :scxml/unknown-target))
      (is (contains? (bad #(assoc % :targets ["desk/status-active" "desk/status-closed"])) :scxml/many-targets))
      (is (contains? (bad #(assoc % :conds ["(not edn"])) :scxml/bad-cond))
      (is (contains? (bad #(assoc % :conds ["\"a string\""])) :scxml/bad-cond))
      (is (contains? (bad #(assoc % :event ["retract"])) :scxml/retract-not-closing)
          "on_delete must close on a final state")
      (is (contains? (bad #(assoc % :assign [{:id "a" :location [] :expr ["v"]}])) :scxml/assign-location))
      (is (contains? (bad #(assoc % :assign [{:id "a" :location ["desk/tags"] :expr []}])) :scxml/assign-without-expr)))
    (testing "a cond that fails to read blocks its transition in the evaluator"
      (let [m2 (update m :transitions (fn [ts] (mapv #(if (= "desk/t-start" (:id %)) (assoc % :conds ["(not edn"]) %) ts)))
            r (sm/transition @db0 m2 "desk/task-d" "start")]
        (is (= :blocked (:reason r)))
        (is (contains? (get-in r [:blocked 0 :why]) :cond-error))))
    (testing "an unfillable {relation} blocks its transition, as sldb effects_of"
      (let [m3 (update m :transitions (fn [ts] (mapv #(if (= "desk/t-start" (:id %))
                                                        (assoc-in % [:assign 0 :expr] ["for {desk/task-type}"]) %) ts)))
            r (sm/transition @db0 m3 "desk/task-d" "start")]
        (is (= [{:transition "desk/t-start" :why {:unfilled "desk/task-type"}}] (:blocked r)))))))
