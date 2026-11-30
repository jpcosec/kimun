(ns kimun.kernel.action.hooks
  "Acción, first cut (docs/v2/principios.md; SLDB spec abiertos/hooks.md,
   Definición): a hook is a declared node with an author that carries
   something executable, what fires it (`:on`), its condition (`:when`) and its
   effect. This module does three things and nothing more: it evaluates the
   condition with Consulta (`kimun.kernel.query.datalog`), runs the executable
   part through the port `kimun.kernel.ports.exec` (received as an argument,
   never evaluated here), and returns the result as facts with their origin.

   Its four gates, all said in the hook itself:
   1. the condition: with a `:when` whose Datalog answer is empty the hook
      does not run (`{:status :skipped :reason :condition-false}`);
   2. the author: everything the hook produces carries `:by \"hook <name>
      (declared by <by>)\"`, «sin autor» when its declaration has no `:by`;
   3. the scope: a hook answers only what its effect allows; rejecting from a
      `:calculate` hook, or writing from a `:calculate`-scoped one, is
      `:action/out-of-scope`;
   4. the origin: what a hook calculates is `:how :calculated`, never
      `:declared`.

   A hook never runs because of a query: only by `run!` (an explicit manual
   call or a write that was asked for)."
  (:refer-clojure :exclude [run!])
  (:require [clojure.string :as str]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.graph.types :as types]
            [kimun.kernel.ports.exec :as exec]
            [kimun.kernel.query.datalog :as datalog]))

(defn event-type
  "The trigger keyword of `event`: the keyword itself or the `:type` of an
   event map."
  [event]
  (if (keyword? event) event (:type event)))

(defn select
  "The hooks of `db` whose `:on` contains the type of `event` (a keyword such
   as `:manual` or `:before-write`, or an event map with `:type`), sorted by
   name."
  [db event]
  (let [t (event-type event)]
    (filterv #(contains? (get-in % [:spec :on]) t) (db/hooks db))))

(defn origin
  "The `:by` of everything `hook` produces: `\"hook <name> (declared by <by>)\"`,
   «sin autor» when its declaration carries no `:by`."
  [hook]
  (str "hook " (:name hook) " (declared by " (or (:by hook) "sin autor") ")"))

(defn- condition-holds?
  "True when `hook` has no `:when`, or its Datalog query over `db` answers
   something non-empty."
  [db hook]
  (let [q (get-in hook [:spec :when])]
    (or (nil? q)
        (let [res (datalog/datalog-q db q)]
          (not (or (nil? res) (and (coll? res) (empty? res))))))))

(defn- bad-result
  "Raises `:action/bad-result` for `hook` with message `msg`."
  [hook msg result]
  (err/raise :action/bad-result (str "hook `" (:name hook) "`: " msg)
             {:hook (:name hook) :result (pr-str result)}))

(defn- out-of-scope
  "Raises `:action/out-of-scope` for `hook` with message `msg`."
  [hook msg result]
  (err/raise :action/out-of-scope (str "hook `" (:name hook) "`: " msg)
             {:hook (:name hook) :effect (get-in hook [:spec :effect])
              :scope (get-in hook [:spec :scope]) :result (pr-str result)}))

(defn- relation-name
  "The relation name of `r` for `hook` in `db`: a bare name that the hook's
   context defines resolves to `<context>/<r>`."
  [db hook r]
  (let [s (cond (string? r) r
                (symbol? r) (str r)
                (keyword? r) (subs (str r) 1)
                :else nil)
        ctx (:context hook)]
    (when-not (and s (not (str/blank? s)))
      (bad-result hook (str "a relation must be a non-blank name, got " (pr-str r)) r))
    (if (and ctx (not (str/includes? s "/")) (contains? (db/relations db) (str ctx "/" s)))
      (str ctx "/" s)
      s)))

(defn- node-of
  "The tagged node of value `v` produced by `hook`: a symbol is a term."
  [hook v]
  (let [n (if (symbol? v) {:term (str v)} v)]
    (when (= :unknown (types/node-kind n))
      (bad-result hook (str "a node must be a term (symbol), a scalar or a tagged node, got " (pr-str v)) v))
    n))

(defn- calculated
  "The propositions `[[r a b] ...]` of `result` as maps `{:r :a :b :context
   :how :calculated :by}` with the origin of `hook`."
  [db hook result]
  (let [ps (:propositions result)
        by (origin hook)]
    (when-not (or (nil? ps) (sequential? ps))
      (bad-result hook (str ":propositions must be a sequence of [r a b], got " (pr-str ps)) result))
    (mapv (fn [p]
            (when-not (and (sequential? p) (= 3 (count p)))
              (bad-result hook (str "a proposition is [r a b], got " (pr-str p)) result))
            (let [[r a b] p]
              {:r (relation-name db hook r)
               :a (node-of hook a)
               :b (node-of hook b)
               :context (:context hook)
               :how :calculated
               :by by}))
          ps)))

(defn- judge
  "Applies the scope gate to the raw `result` of `hook` and turns it into the
   answer of `run!`."
  [db hook result]
  (let [{:keys [effect scope]} (:spec hook)
        base {:hook (:name hook) :effect effect :by (origin hook)}]
    (when-not (or (nil? result) (map? result))
      (bad-result hook (str "a hook returns a map ({:propositions [...]} or {:reject reason}), got " (pr-str result)) result))
    (when-let [extra (seq (remove #{:propositions :reject :write} (keys result)))]
      (bad-result hook (str "unknown keys in the result " (pr-str (vec (sort extra)))) result))
    (when (contains? result :write)
      (if (= :calculate scope)
        (out-of-scope hook "its scope is :calculate: it may not write" result)
        (bad-result hook "writing is not part of this cut of Acción" result)))
    (case effect
      :calculate
      (do (when (some? (:reject result))
            (out-of-scope hook "its effect is :calculate: it may not reject a write" result))
          (assoc base :status :calculated :propositions (calculated db hook result)))
      :reject
      (let [reason (:reject result)]
        (when (seq (:propositions result))
          (bad-result hook "a :reject hook answers {:reject reason} or {}, not propositions" result))
        (cond
          (nil? reason) (assoc base :status :passed)
          (and (string? reason) (not (str/blank? reason)))
          (assoc base :status :rejected :rejected true :reason reason)
          :else (bad-result hook (str ":reject must be a non-blank reason string, got " (pr-str reason)) result))))))

(defn- call-executor
  "Runs `hook` on `ctx` through `execute` (an `Executor`, or a function of
   `[hook ctx]`); anything it throws, but an `:action/*` error, becomes
   `:action/failed`."
  [execute hook ctx]
  (err/rescue-any
   (fn [e]
     (if (some-> (ex-data e) :type namespace (= "action"))
       (throw e)
       (err/raise :action/failed (str "hook `" (:name hook) "` failed: " (ex-message e))
                  {:hook (:name hook)})))
   (if (fn? execute)
     (execute hook ctx)
     (exec/execute execute hook ctx))))

(defn run!
  "Runs `hook` (a descriptor of `kimun.kernel.graph.db/hooks`) for `event`
   (`{:type :manual|:before-write :subject s :text final-text}`) over `db`,
   running its code through `:execute`. Raises `:action/not-triggered` when
   the hook's `:on` does not contain the event type. Returns:
   - `{:status :skipped :reason :condition-false :hook :effect :by}` when its
     `:when` answers nothing (the code does not run);
   - for `:calculate`, `{:status :calculated :hook :effect :by :propositions
     [{:r :a :b :context :how :calculated :by}]}`;
   - for `:reject`, `{:status :rejected :rejected true :reason s ...}` or
     `{:status :passed ...}`.
   The code receives `{:event :subject :db-summary :text}` and returns
   `{:propositions [[r a b] ...]}` or `{:reject reason}` (`{}` or nil: nothing);
   any other answer is `:action/bad-result`, and one beyond the hook's effect or
   scope `:action/out-of-scope`."
  [db hook event {:keys [execute]}]
  (let [t (event-type event)
        base {:hook (:name hook) :effect (get-in hook [:spec :effect]) :by (origin hook)}]
    (when-not (contains? (get-in hook [:spec :on]) t)
      (err/raise :action/not-triggered
                 (str "hook `" (:name hook) "` is not fired by " (pr-str t) "; its :on is " (pr-str (get-in hook [:spec :on])))
                 {:hook (:name hook) :event t}))
    (if-not (condition-holds? db hook)
      (assoc base :status :skipped :reason :condition-false)
      (let [ctx (cond-> {:event t
                         :subject (when (map? event) (:subject event))
                         :db-summary (db/summary db)}
                  (and (map? event) (contains? event :text)) (assoc :text (:text event)))]
        (judge db hook (call-executor execute hook ctx))))))

(defn guard-write!
  "Runs every `:before-write` hook of `db` (by name) for the write of `text` to
   `subject`, after whatever check the caller already made. The first that
   rejects raises `:action/rejected` with `{:hook name :reason s :subject}`
   and nothing else runs. Returns the results of the hooks that ran (empty
   when there are none)."
  [db subject text opts]
  (reduce (fn [acc hook]
            (let [res (run! db hook {:type :before-write :subject subject :text text} opts)]
              (when (= :rejected (:status res))
                (err/raise :action/rejected
                           (str "hook `" (:name hook) "` rejected the write of " subject ": " (:reason res))
                           {:hook (:name hook) :reason (:reason res) :subject subject}))
              (conj acc res)))
          []
          (select db :before-write)))
