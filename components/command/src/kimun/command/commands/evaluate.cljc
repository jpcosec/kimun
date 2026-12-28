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
            [kimun.contributor.interface.contributor :as machine]
            [kimun.envelope.interface :as env]
            [kimun.graph-analysis.interface.traversal :as traversal]
            [kimun.declaration-files.interface.declaration-files :as ops-declare]
            [kimun.search.interface.search :as search]
            [kimun.shacl.interface.shacl :as shacl]))

(defn- resolve-all
  "Resolves `symbols` in one read-only session: the terms, or a failure envelope
   (`eval/ambiguous` exit 2, `eval/missing` exit 1) for the first that does not resolve."
  [sdk cwd symbols]
  (let [{:keys [unresolved] :as res} (search/resolve-terms sdk cwd symbols)
        bad unresolved]
    (cond
      (nil? bad) res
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
  "The nodes term `t` is joined to (the existing traversal, reused): none for a
   term the graph does not have."
  [t opts {:keys [cwd]}]
  (try (:neighbors (traversal/neighbors (:sdk opts) cwd t nil))
       (catch clojure.lang.ExceptionInfo e
         (if (= :graph/missing (:type (ex-data e))) [] (throw e)))))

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

(defn check-cmd
  "`kimun check A [--context C]`: for each fact whose subject is A, its operational
   value (SHACL: :true | :false | :unknown, or :unavailable without the semantic
   adapter) against the shapes of context C (default: the fact's own); and the
   state of A's anchors (the existing `declare anchors`). When a fact is `:false` (a
   shape reports a violation on it) the answer is the failure `check/violated`, exit 3
   as `check` with no name, with the same data; a fact no shape covers or that could not be judged
   does not fail it. The shapes are judged with the facts of every context together,
   except the statements not in force on the date `--as-of` (today without it): what was
   left out is under `:not-in-force` and the answer has a `:report` (`shacl/term-judged`)."
  [args opts {:keys [cwd] :as ctx}]
  (arity! "check" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [a (first terms)
              {:keys [facts] :as judged} (shacl/term-judged (:sdk opts) cwd a (select-keys opts [:context :as-of]))
              data (merge {:term a :facts facts :anchors (ops-declare/anchors-about a ctx)}
                          (select-keys judged [:not-in-force :report]))
              broken (filter #(= :false (:value %)) facts)]
          (if (seq broken)
            (env/failure :check/violated
                         (str (count broken) " of " (count facts) " facts about `" a "` break a rule"
                              (when (:context opts) (str " of context " (:context opts)))
                              " (" (str/join ", " (sort (distinct (mapcat :shapes broken)))) "), judged with the facts of every context together"
                              (when (pos? (get-in judged [:not-in-force :count] 0))
                                (str " except " (get-in judged [:not-in-force :count]) " not in force"))
                              ": "
                              (str/join "; " (distinct (keep :message (mapcat :results broken)))))
                         data 3)
            (env/ok "check" {:data data}))))))

(defn- advance!
  "`next A --advance [EVENT]`: takes the transition of A's state. With no EVENT the state
   must accept exactly one."
  [sdk cwd a hit event]
  (let [events (:events hit)
        event (or event (when (= 1 (count events)) (first events)))]
    (if-not event
      (env/failure :eval/ambiguous
                   (str "`" a "` in state `" (:state hit) "` accepts " (count events) " events; name one: kimun next " a " --advance --event E")
                   {:term a :events events} 2)
      (let [{t :transition written :written} (machine/advance! sdk cwd a hit event)]
        (if-not (:allowed? t)
          (env/failure :action/rejected (str "transition `" event "` is not allowed: " (name (or (:reason t) :blocked)))
                       (select-keys t [:reason :blocked :from :event]) 3)
          (env/ok "next" {:data {:term a :machine (:machine hit) :from (:from t) :to (:target t)
                                 :event event :written written}}))))))

(defn next-cmd
  "`kimun next A [--advance [--event E]]`: A's current state in its SCXML machine and
   the events its state accepts, or, with `--advance`, the transition taken; a term
   without a machine is `eval/missing` (exit 1)."
  [args opts {:keys [cwd]}]
  (arity! "next" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all (:sdk opts) cwd args)]
    (or failure
        (let [a (first terms)
              hit (machine/term-state (:sdk opts) cwd a)]
          (cond
            (nil? hit) (env/failure :eval/missing (str "`" a "` has no state in any state machine") {:term a} 1)
            (:advance opts) (advance! (:sdk opts) cwd a hit (some-> (:event opts) str))
            :else (env/ok "next" {:data {:term a :machine (:machine hit) :state (:state hit) :events (:events hit)}}))))))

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
