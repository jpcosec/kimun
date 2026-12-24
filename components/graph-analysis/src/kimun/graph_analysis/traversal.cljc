(ns kimun.graph-analysis.traversal
  "Questions asked of a project's whole graph, over its `(graph-data …)` views: edges, one
   node, neighbors, closures, tops and text search."
  (:require [clojure.string :as str]
            [kimun.project-session.interface :as project-session])
  (:refer-clojure :exclude [descendants parents]))

(def ^:private traversal-limit
  "Edges read when a traversal walks the graph: `(graph-data …)` caps what it
   returns, and a traversal that walked a truncated graph would answer wrong."
  1000000)

(defn- walk-graph
  "`[nodes edges]` of the whole graph of the project: the same `(graph-data …)`
   `graph data` shows, read without the display cap."
  [sdk cwd]
  (let [[g] (project-session/eval-ro sdk cwd (list 'graph-data {:limit traversal-limit}))]
    [(or (:nodes g) []) (or (:edges g) [])]))

(defn- edge->view
  "An edge as the traversal answers show it: the node at `side` and the rest."
  [edge side]
  (let [other (if (= side :from) (:target edge) (:source edge))]
    {:node other :relation (:relation edge) :context (:context edge) :at (:at edge)
     :proposition (:id edge)}))

(defn- label-of
  "The text a node shows: its `:label`, else its `:semantics` `term` or `label`, else its `:id`."
  [n]
  (or (:label n) (get-in n [:semantics :term]) (get-in n [:semantics :label]) (:id n)))

(defn- rank
  "How well a node matches `query` (lower is better): 0 the label is the query, 1 it starts
   with it, 2 the id is the query, 3 the label holds it, 4 the id holds it, nil no match."
  [n query]
  (let [q (str/lower-case query)
        label (str/lower-case (str (label-of n)))
        id (str/lower-case (str (:id n)))]
    (cond
      (= label q) 0
      (str/starts-with? label q) 1
      (= id q) 2
      (str/includes? label q) 3
      (str/includes? id q) 4
      :else nil)))

(defn edges-from
  "The propositions whose subject is `id`: `{:node :count :edges}`."
  [sdk cwd id]
  (let [[_ edges] (walk-graph sdk cwd)
        hits (filter #(= id (:source %)) edges)]
    {:node id
     :count (count hits)
     :edges (mapv #(edge->view % :from) hits)}))

(defn edges-to
  "The propositions whose object is `id`: `{:node :count :edges}`."
  [sdk cwd id]
  (let [[_ edges] (walk-graph sdk cwd)
        hits (filter #(= id (:target %)) edges)]
    {:node id
     :count (count hits)
     :edges (mapv #(edge->view % :to) hits)}))

(defn node-detail
  "`{:node :out :in}` of the node `id`, or nil when the graph has no such node."
  [sdk cwd id]
  (let [[nodes edges] (walk-graph sdk cwd)
        n (first (filter #(= id (:id %)) nodes))]
    (when n
      {:node n
       :out (mapv #(edge->view % :from) (filter #(= id (:source %)) edges))
       :in (mapv #(edge->view % :to) (filter #(= id (:target %)) edges))})))

(defn neighbors
  "The nodes `id` is joined to by any relation, or by `rel` when given: `{:node :relation
   :count :neighbors}`."
  [sdk cwd id rel]
  (let [[_ edges] (walk-graph sdk cwd)
        touching (filter #(or (= id (:source %)) (= id (:target %))) edges)
        picked (if rel (filter #(= rel (:relation %)) touching) touching)]
    {:node id
     :relation rel
     :count (count picked)
     :neighbors (mapv (fn [e]
                        {:node (if (= id (:source e)) (:target e) (:source e))
                         :relation (:relation e)
                         :direction (if (= id (:source e)) "out" "in")})
                      picked)}))

(defn descendants
  "The transitive closure of `id` over relation `rel`, nearest first; a cycle is walked once."
  [sdk cwd id rel]
  (let [[_ edges] (walk-graph sdk cwd)
        next-of (reduce (fn [acc e]
                          (if (= rel (:relation e))
                            (update acc (:source e) (fnil conj []) (:target e))
                            acc))
                        {} edges)]
    (loop [seen [id] seen-set #{id} level [id]]
      (let [found (vec (distinct (remove seen-set (mapcat #(get next-of % []) level))))]
        (if (empty? found)
          {:node id :relation rel :count (dec (count seen))
           :descendants (vec (rest seen))}
          (recur (into seen found) (into seen-set found) found))))))

(defn parents
  "The nodes that reach `id` in one step over `rel`, ordered by node."
  [sdk cwd id rel]
  (let [[_ edges] (walk-graph sdk cwd)
        found (->> edges
                   (filter #(and (= rel (:relation %)) (= id (:target %))))
                   (map #(edge->view % :to))
                   (sort-by (comp str :node))
                   vec)]
    {:node id :relation rel :count (count found) :parents found}))

(defn roots
  "The tops of relation `rel`: the nodes that reach another node over it and that no other
   node reaches over it. Ordered by node."
  [sdk cwd rel]
  (let [[_ edges] (walk-graph sdk cwd)
        of-r (filter #(= rel (:relation %)) edges)
        reaching (set (map :source of-r))
        reached (set (map :target of-r))
        tops (->> (remove reached reaching) sort vec)]
    {:relation rel :count (count tops) :roots tops}))

(defn find-nodes
  "The nodes whose ID or label holds `query`, case insensitive, best match first, at most
   `limit`, of `kind` when given."
  [sdk cwd query kind limit]
  (let [[nodes _] (walk-graph sdk cwd)]
    (->> nodes
         (keep (fn [n] (when-let [r (rank n query)] (assoc n ::rank r))))
         (filter #(or (nil? kind) (= kind (name (or (:kind %) "")))))
         (sort-by (juxt ::rank (comp str :id)))
         (take limit)
         (mapv #(dissoc % ::rank)))))
