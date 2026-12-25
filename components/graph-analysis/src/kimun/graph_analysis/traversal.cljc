(ns kimun.graph-analysis.traversal
  "Questions asked of a project's whole graph, over its `(graph-data …)` views: edges, one
   node, neighbors, closures, tops and text search."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.project-session.interface :as project-session])
  (:refer-clojure :exclude [descendants parents]))

(def ^:private traversal-limit
  "Edges read when a traversal walks the graph: `(graph-data …)` caps what it
   returns, and a traversal that walked a truncated graph would answer wrong."
  1000000)

(def ^:private suggestions
  "How many look-alikes an unknown name is answered with."
  5)

(defn- distance
  "Edit distance between strings `a` and `b`."
  [a b]
  (peek (reduce (fn [row [i ca]]
                  (reduce (fn [out [j cb]]
                            (conj out (min (inc (peek out))
                                           (inc (nth row (inc j)))
                                           (+ (nth row j) (if (= ca cb) 0 1)))))
                          [(inc i)]
                          (map-indexed vector b)))
                (vec (range (inc (count b))))
                (map-indexed vector a))))

(defn- similar-names
  "Up to `suggestions` of `names` that hold `wanted`, or are a few edits from it."
  [wanted names]
  (let [w (str/lower-case wanted)
        near (max 2 (quot (count w) 4))]
    (->> names
         (keep (fn [n]
                 (let [l (str/lower-case n)]
                   (cond
                     (str/includes? l w) [0 (count l) n]
                     (< near (abs (- (count l) (count w)))) nil
                     :else (let [d (distance w l)]
                             (when (<= d near) [1 d n]))))))
         sort
         (take suggestions)
         (mapv peek))))

(defn- and-similar [message similar]
  (if (seq similar) (str message "; similar: " (str/join ", " similar)) message))

(defn- known-node!
  "Raises `:graph/missing` when `id` is no node of `nodes`, naming the look-alikes."
  [nodes id]
  (when-not (some #(= id (:id %)) nodes)
    (let [similar (similar-names id (map (comp str :id) nodes))]
      (err/raise :graph/missing
                 (and-similar (str "no node " (pr-str id) " in the graph") similar)
                 (cond-> {:node id} (seq similar) (assoc :similar similar))))))

(defn- relation-named
  "The relation `wanted` names among `relations`: itself, or the only one that
   has it as its name without the context. Raises `:graph/ambiguous` with the
   `:candidates`, or `:graph/unknown-relation`."
  [relations wanted]
  (let [all (sort (distinct relations))
        bare #(subs % (inc (str/last-index-of % "/" (dec (count %)))))
        candidates (if (some #{wanted} all)
                     [wanted]
                     (filterv #(and (str/includes? % "/") (= wanted (bare %))) all))]
    (case (count candidates)
      1 (first candidates)
      0 (let [similar (similar-names wanted all)]
          (err/raise :graph/unknown-relation
                     (and-similar (str "no relation " (pr-str wanted) " is declared") similar)
                     (cond-> {:relation wanted} (seq similar) (assoc :similar similar))))
      (err/raise :graph/ambiguous
                 (str "relation " (pr-str wanted) " is declared in several contexts: " (str/join ", " candidates))
                 {:relation wanted :candidates candidates}))))

(defn- walk-graph
  "`{:nodes :edges :relations}` of the whole graph of the project: the same
   `(graph-data …)` `graph data` shows, read without the display cap, and the
   names of the relations declared or used."
  [sdk cwd]
  (let [[g declared] (project-session/eval-ro sdk cwd (list 'graph-data {:limit traversal-limit})
                                              '(vec (keys (relations))))]
    {:nodes (or (:nodes g) [])
     :edges (or (:edges g) [])
     :relations (concat (map str declared) (keep :relation (:edges g)))}))

(defn- asked
  "The graph of the project with the names of a question checked: every one of
   `ids` is a node, and `:relation` is the full name of `rel` (nil without one)."
  [sdk cwd ids rel]
  (let [{:keys [nodes relations] :as g} (walk-graph sdk cwd)]
    (run! #(known-node! nodes %) ids)
    (assoc g :relation (some->> rel (relation-named relations)))))

(defn resolve-names
  "The full name of relation `rel` (nil without one) once every one of `:nodes`
   is known to be a node of the graph of the project, for a question that is
   asked through the SDK: `{:nodes [id] :relation rel}`."
  [sdk cwd {:keys [nodes relation]}]
  (:relation (asked sdk cwd nodes relation)))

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
  (let [{:keys [edges]} (asked sdk cwd [id] nil)
        hits (filter #(= id (:source %)) edges)]
    {:node id
     :count (count hits)
     :edges (mapv #(edge->view % :from) hits)}))

(defn edges-to
  "The propositions whose object is `id`: `{:node :count :edges}`."
  [sdk cwd id]
  (let [{:keys [edges]} (asked sdk cwd [id] nil)
        hits (filter #(= id (:target %)) edges)]
    {:node id
     :count (count hits)
     :edges (mapv #(edge->view % :to) hits)}))

(defn node-detail
  "`{:node :out :in}` of the node `id`."
  [sdk cwd id]
  (let [{:keys [nodes edges]} (asked sdk cwd [id] nil)]
    {:node (first (filter #(= id (:id %)) nodes))
     :out (mapv #(edge->view % :from) (filter #(= id (:source %)) edges))
     :in (mapv #(edge->view % :to) (filter #(= id (:target %)) edges))}))

(defn neighbors
  "The nodes `id` is joined to by any relation, or by `rel` when given: `{:node :relation
   :count :neighbors}`."
  [sdk cwd id rel]
  (let [{:keys [edges] rel :relation} (asked sdk cwd [id] rel)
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
  (let [{:keys [edges] rel :relation} (asked sdk cwd [id] rel)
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
  (let [{:keys [edges] rel :relation} (asked sdk cwd [id] rel)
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
  (let [{:keys [edges] rel :relation} (asked sdk cwd [] rel)
        of-r (filter #(= rel (:relation %)) edges)
        reaching (set (map :source of-r))
        reached (set (map :target of-r))
        tops (->> (remove reached reaching) sort vec)]
    {:relation rel :count (count tops) :roots tops}))

(defn find-nodes
  "The nodes whose ID or label holds `query`, case insensitive, best match first, at most
   `limit`, of `kind` when given."
  [sdk cwd query kind limit]
  (let [{:keys [nodes]} (walk-graph sdk cwd)]
    (->> nodes
         (keep (fn [n] (when-let [r (rank n query)] (assoc n ::rank r))))
         (filter #(or (nil? kind) (= kind (name (or (:kind %) "")))))
         (sort-by (juxt ::rank (comp str :id)))
         (take limit)
         (mapv #(dissoc % ::rank)))))
