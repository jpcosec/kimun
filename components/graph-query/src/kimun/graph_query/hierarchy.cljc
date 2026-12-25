(ns kimun.graph-query.hierarchy
  "The functions a translated query calls in this process: the class hierarchy of
   the view asking, found by the key of the view, and the mean of `avg`."
  (:require [kimun.graph.interface.hierarchy :as hierarchy]))

(defonce ^:private views (atom {}))

(defn register!
  "Keeps for the view `token` the db its queries are over."
  [token db]
  (swap! views assoc token
         (let [idx (delay (hierarchy/db-index db))]
           {:idx idx
            :pairs (delay
                     (let [idx @idx
                           terms (into (set (for [p (:propositions db)
                                                  node [(:a p) (:b p)]
                                                  :when (and (map? node) (contains? node :term))]
                                              (:term node)))
                                       (concat (keys idx) (apply concat (vals idx))))]
                       (vec (distinct (for [t terms
                                            sup (cons t (hierarchy/ancestors idx t))]
                                        [t sup])))))})))

(defn forget!
  "Drops what `register!` kept for `token`."
  [token]
  (swap! views dissoc token))

(defn- index-of [token] @(:idx (get @views token)))

(defn descends?
  "`subclass*` as a predicate."
  [token sub sup]
  (hierarchy/descends? (index-of token) sup false sub))

(defn matches?
  "`types/matches-term?`."
  [token target exact? t]
  (hierarchy/descends? (index-of token) target (boolean exact?) t))

(defn pairs
  "`subclass*` as a relation: every `[sub sup]`."
  [token]
  @(:pairs (get @views token)))

(defn avg
  "The aggregate `avg`, exact as `kimun.datom-mapping.datalog` answers it."
  [values]
  (/ (reduce + 0 values) (count values)))

(defn registered
  "How many tokens are registered."
  []
  (count @views))
