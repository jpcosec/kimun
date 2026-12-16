(ns kimun.cli.commands.evaluate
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
            [kimun.cli.args :as cli-args]
            [kimun.cli.commands.graph :as graph]
            [kimun.out.interface.out :as out]
            [kimun.ops.interface.stores :as ops-stores]))

(defn- resolve-all
  "Resolves `symbols` in one read-only session: the terms, or a failure envelope
   (`eval/ambiguous` exit 2, `eval/missing` exit 1) for the first that does not resolve."
  [cwd symbols]
  (let [rs (apply ops-stores/eval-ro cwd (map #(list 'resolve-symbol %) symbols))
        bad (first (remove #(= :resolved (:status %)) rs))]
    (cond
      (nil? bad) {:terms (mapv :term rs) :resolutions rs}
      (= :ambiguous (:status bad))
      {:failure (out/failure :eval/ambiguous
                             (str "`" (:symbol bad) "` names several terms: " (str/join ", " (:candidates bad)))
                             (select-keys bad [:symbol :candidates]) 2)}
      :else
      {:failure (out/failure :eval/missing
                             (str "no term is named `" (:symbol bad) "`"
                                  (when (seq (:suggestions bad))
                                    (str "; did you mean " (str/join ", " (:suggestions bad)) "?")))
                             (select-keys bad [:symbol :suggestions]) 1)})))

(defn- arity! [verb args n what]
  (when-not (= n (count args))
    (cli-args/usage! verb nil (str "`kimun " verb "` takes " what) {:args (vec args)})))

(defn- neighbors-of
  "The `graph neighbors` answer for term `t` (the existing traversal, reused)."
  [t ctx]
  (get-in (graph/neighbors-cmd [t] {} ctx) [:data :neighbors]))

(defn related-cmd
  "`kimun related A`: the terms A is joined to, by any relation."
  [args _opts {:keys [cwd] :as ctx}]
  (arity! "related" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all cwd args)]
    (or failure
        (out/ok "related" {:data {:term (first terms) :neighbors (neighbors-of (first terms) ctx)}}))))

(defn rel-cmd
  "`kimun rel A B`: the relations between A and B, in both directions."
  [args _opts {:keys [cwd] :as ctx}]
  (arity! "rel" args 2 "two symbols A B")
  (let [{:keys [terms failure]} (resolve-all cwd args)]
    (or failure
        (let [[a b] terms]
          (out/ok "rel" {:data {:a a :b b
                                :relations (filterv #(= b (:node %)) (neighbors-of a ctx))}})))))

(defn common-cmd
  "`kimun common A B`: the terms both A and B are joined to."
  [args _opts {:keys [cwd] :as ctx}]
  (arity! "common" args 2 "two symbols A B")
  (let [{:keys [terms failure]} (resolve-all cwd args)]
    (or failure
        (let [[a b] terms
              na (set (map :node (neighbors-of a ctx)))
              nb (set (map :node (neighbors-of b ctx)))]
          (out/ok "common" {:data {:a a :b b :common (vec (sort (set/intersection na nb)))}})))))

(defn check-cmd
  "`kimun check A`: for each fact whose subject is A, its operational value (SHACL:
   :true | :false | :unknown, or :unavailable without the semantic adapter)."
  [args _opts {:keys [cwd]}]
  (arity! "check" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all cwd args)]
    (or failure
        (let [a (first terms)
              [facts] (ops-stores/eval-ro
                       cwd
                       (list 'let ['rows (list :results (list 'about a {:exact true}))]
                             (list 'vec
                                   (list 'for ['r 'rows
                                               :when (list '= :a (list :side 'r))
                                               :let ['p (list :proposition 'r)]]
                                         (list 'merge
                                               (list 'select-keys 'p [:id :r :b])
                                               (list 'try (list 'select-keys (list 'operational-value (list :id 'p)) [:value :shapes :results])
                                                     (list 'catch 'Exception '_ {:value :unavailable})))))))]
          (out/ok "check" {:data {:term a :facts facts}})))))

(defn next-cmd
  "`kimun next A`: A's current state in its SCXML machine and the events its state
   accepts; a term without a machine is `eval/missing` (exit 1)."
  [args _opts {:keys [cwd]}]
  (arity! "next" args 1 "one symbol A")
  (let [{:keys [terms failure]} (resolve-all cwd args)]
    (or failure
        (let [a (first terms)
              ;; the machine where A has a real state ({:state s}); not-target, none,
              ;; ambiguous or unbound answers are no state (the session exposes only
              ;; the two-argument scxml-current-state)
              [machines] (ops-stores/eval-ro cwd '(scxml-machines))
              ms (vec (map :id machines))
              states (when (seq ms)
                       (apply ops-stores/eval-ro cwd (map #(list 'scxml-current-state % a) ms)))
              hit (first (keep (fn [[mid s]] (when (and (map? s) (:state s)) {:machine mid :state (:state s)}))
                               (map vector ms states)))]
          (if-not hit
            (out/failure :eval/missing (str "`" a "` has no state in any state machine") {:term a} 1)
            (let [m (first (filter #(= (:machine hit) (:id %)) machines))
                  events (vec (distinct (mapcat :event (filter #(= (:state hit) (:source %)) (:transitions m)))))]
              (out/ok "next" {:data {:term a :machine (:machine hit) :state (:state hit) :events events}})))))))

(def ^:private retired
  "The stub subcommands the redesign retires, with what replaces each."
  {"anchors" "`kimun declare anchors` (the anchors of the declarations, with their state)"
   "anchor" "`kimun declare add --to FILE '(R A (at \"path\" …))'` (an anchor is a proposition about an (at …) node)"
   "derive" "`(generated path recipe)` and `kimun declare generate [--check]` (derived documents and what is stale)"})

(defn retired-cmd
  "Answers `cli/usage` naming the replacement of a retired evaluator stub."
  [verb]
  (fn [_args _opts _ctx]
    (out/failure :cli/usage (str "`kimun " verb "` was retired; use " (get retired verb))
                 {:group verb :replacement (get retired verb)} 6)))
