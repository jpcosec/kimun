(ns kimun.command.commands.evaluate
  "The anchored evaluator's verbs (docs/v2/drafts/diseno-evaluador-anclado.md, approved
   by the owner on 2026-12-16 with «no tengamos cosas implementadas 2 veces»): each verb
   resolves its symbols with the SDK `resolve-symbol` (never choosing among candidates:
   ambiguous is exit 2, missing exit 1 with suggestions) and then delegates to what
   already exists — the `graph` traversals for `rel`/`related`/`common`, the SDK
   `operational-value` and SHACL for `check`, the SCXML functions for `next`. The
   retired stubs (`anchors`, `anchor add`, `derive`) answer `cli/usage` naming their
   replacement."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.command.commands.graph :as graph]
            [kimun.envelope.interface :as env]
            [kimun.declaration-files.interface.declaration-files :as ops-declare]
            [kimun.project-session.interface :as project-session]))

(defn- resolve-all
  "Resolves `symbols` in one read-only session: the terms, or a failure envelope
   (`eval/ambiguous` exit 2, `eval/missing` exit 1) for the first that does not resolve."
  [sdk cwd symbols]
  (let [rs (apply project-session/eval-ro sdk cwd (map #(list 'resolve-symbol %) symbols))
        bad (first (remove #(= :resolved (:status %)) rs))]
    (cond
      (nil? bad) {:terms (mapv :term rs) :resolutions rs}
      (= :ambiguous (:status bad))
      {:failure (env/failure :eval/ambiguous
                             (str "`" (:symbol bad) "` names several terms: " (str/join ", " (:candidates bad)))
                             (select-keys bad [:symbol :candidates]) 2)}
      :else
      {:failure (env/failure :eval/missing
                             (str "no term is named `" (:symbol bad) "`"
                                  (when (seq (:suggestions bad))
                                    (str "; did you mean " (str/join ", " (:suggestions bad)) "?")))
                             (select-keys bad [:symbol :suggestions]) 1)})))

(defn- arity! [verb args n what]
  (when-not (= n (count args))
    (cli-args/usage! verb nil (str "`kimun " verb "` takes " what) {:args (vec args)})))

(defn- neighbors-of
  "The `graph neighbors` answer for term `t` (the existing traversal, reused)."
  [t opts ctx]
  (get-in (graph/neighbors-cmd [t] (select-keys opts [:sdk]) ctx) [:data :neighbors]))

(defn related-cmd
  "`kimun related A`: the terms A is joined to, by any relation."
  [args opts {:keys [cwd] :as ctx}]
  (arity! "related" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (env/ok "related" {:data {:term (first terms) :neighbors (neighbors-of (first terms) opts ctx)}}))))

(defn rel-cmd
  "`kimun rel A B`: the relations between A and B, in both directions."
  [args opts {:keys [cwd] :as ctx}]
  (arity! "rel" args 2 "two symbols A B")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [[a b] terms]
          (env/ok "rel" {:data {:a a :b b
                                :relations (filterv #(= b (:node %)) (neighbors-of a opts ctx))}})))))

(defn common-cmd
  "`kimun common A B`: the terms both A and B are joined to."
  [args opts {:keys [cwd] :as ctx}]
  (arity! "common" args 2 "two symbols A B")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [[a b] terms
              na (set (map :node (neighbors-of a opts ctx)))
              nb (set (map :node (neighbors-of b opts ctx)))]
          (env/ok "common" {:data {:a a :b b :common (vec (sort (set/intersection na nb)))}})))))

(defn- anchors-about
  "The `declare anchors` rows (the existing anchor states) of the propositions
   whose other endpoint is term `a`: where A's anchors stand today."
  [a ctx]
  (let [rows (get-in (ops-declare/anchors [] {} ctx) [:data :anchors])]
    (vec (for [r rows
               :when (= a (get-in r [:other :term]))]
           (select-keys r [:proposition :r :anchor :status :ref])))))

(defn check-cmd
  "`kimun check A [--context C]`: for each fact whose subject is A, its operational
   value (SHACL: :true | :false | :unknown, or :unavailable without the semantic
   adapter) against the shapes of context C (default: the fact's own); and the
   state of A's anchors (the existing `declare anchors`)."
  [args opts {:keys [cwd] :as ctx}]
  (arity! "check" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [a (first terms)
              [facts] (project-session/eval-ro (:sdk opts)
                       cwd
                       (list 'let ['rows (list :results (list 'about a {:exact true}))]
                             (list 'vec
                                   (list 'for ['r 'rows
                                               :when (list '= :a (list :side 'r))
                                               :let ['p (list :proposition 'r)]]
                                         (list 'merge
                                               (list 'select-keys 'p [:id :r :b])
                                               (list 'try (list 'select-keys (list 'operational-value (list :id 'p) (select-keys opts [:context])) [:value :shapes :results])
                                                     (list 'catch 'Exception '_ {:value :unavailable})))))))]
          (env/ok "check" {:data {:term a :facts facts :anchors (anchors-about a ctx)}})))))

(defn- advance!
  "`next A --advance [EVENT]`: evaluates the transition with the existing
   `scxml-transition` (which writes nothing) and applies each of its mutations with
   the existing `assert!` (persisted declaration, through the activity log, so
   `kimun history revert` undoes it), each new value replacing the standing one
   (`:replaces`, append-only). With no EVENT the state must accept exactly one."
  [sdk cwd a hit events event]
  (let [event (or event (when (= 1 (count events)) (first events)))]
    (if-not event
      (env/failure :eval/ambiguous
                   (str "`" a "` in state `" (:state hit) "` accepts " (count events) " events; name one: kimun next " a " --advance --event E")
                   {:term a :events events} 2)
      (let [[t] (project-session/eval-ro sdk cwd (list 'scxml-transition (:machine hit) a event))]
        (if-not (:allowed? t)
          (env/failure :action/rejected (str "transition `" event "` is not allowed: " (name (or (:reason t) :blocked)))
                       (select-keys t [:reason :blocked :from :event]) 3)
          (let [forms (vec (for [m (:mutations t)
                                 [v rid] (map vector (:values m) (concat (:replaces m) (repeat nil)))]
                             (list 'assert! (:property m) {:term (:node m)} v
                                   (cond-> {:reason (str "kimun next --advance: " event " (" (:from t) " -> " (:target t) ")")}
                                     rid (assoc :replaces rid)))))
                res (apply project-session/eval-rw sdk cwd forms)]
            (env/ok "next" {:data {:term a :machine (:machine hit) :from (:from t) :to (:target t)
                                   :event event :written (count res)}})))))))

(defn next-cmd
  "`kimun next A [--advance [--event E]]`: A's current state in its SCXML machine and
   the events its state accepts, or, with `--advance`, the transition taken; a term
   without a machine is `eval/missing` (exit 1)."
  [args opts {:keys [cwd]}]
  (arity! "next" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [a (first terms)
              ;; the machine where A has a real state ({:state s}); not-target, none,
              ;; ambiguous or unbound answers are no state (the session exposes only
              ;; the two-argument scxml-current-state)
              [machines] (project-session/eval-ro (:sdk opts) cwd '(scxml-machines))
              ms (vec (map :id machines))
              states (when (seq ms)
                       (apply project-session/eval-ro (:sdk opts) cwd (map #(list 'scxml-current-state % a) ms)))
              hit (first (keep (fn [[mid s]] (when (and (map? s) (:state s)) {:machine mid :state (:state s)}))
                               (map vector ms states)))]
          (if-not hit
            (env/failure :eval/missing (str "`" a "` has no state in any state machine") {:term a} 1)
            (let [m (first (filter #(= (:machine hit) (:id %)) machines))
                  events (vec (distinct (mapcat :event (filter #(= (:state hit) (:source %)) (:transitions m)))))]
              (if (:advance opts)
                (advance! (:sdk opts) cwd a hit events (some-> (:event opts) str))
                (env/ok "next" {:data {:term a :machine (:machine hit) :state (:state hit) :events events}}))))))))

(def ^:private retired
  "The stub subcommands the redesign retires, with what replaces each."
  {"anchors" "`kimun declare anchors` (the anchors of the declarations, with their state)"
   "anchor" "`kimun declare add --to FILE '(R A (at \"path\" …))'` (an anchor is a proposition about an (at …) node)"
   "derive" "`(generated path recipe)` and `kimun declare generate [--check]` (derived documents and what is stale)"})

(defn retired-cmd
  "Answers `cli/usage` naming the replacement of a retired evaluator stub."
  [verb]
  (fn [_args _opts _ctx]
    (env/failure :cli/usage (str "`kimun " verb "` was retired; use " (get retired verb))
                 {:group verb :replacement (get retired verb)} 6)))
