(ns kimun.graph-analysis.sdk
  "Graph analysis functions of the SDK: graph data, cycles, neighborhoods, centrality, paths, order, components and similarity."
  (:require [clojure.string :as str]
            [kimun.graph-analysis.interface.graph-analysis :as analysis]
            [kimun.graph-analysis.analysis :as analysis-impl]
            [kimun.graph-analysis.io :as io]
            [kimun.session.interface.session :as session]
            [kimun.graph-model.interface :as graph-db]))

(defn- node-label
  "Compact human-readable label for a `kimun.graph-model.model` node entry."
  [id {:keys [type semantics]}]
  (case type
    "term" (or (:term semantics) id)
    "anchor" (let [p (:path semantics)
                   loc (:locator semantics)]
               (if (seq loc) (str p " " (pr-str loc)) p))
    "files" (or (:pattern semantics) id)
    "generated" (or (:path semantics) id)
    "proposition" (subs (or (:id semantics) id) 0 (min 10 (count (or (:id semantics) id))))
    (str (or (:value semantics) id))))

(defn graph-from-db
  "Projects `kimun.graph.db` into `{:nodes :edges :stats}` via `graph-db/db->graph`,
   every proposition included, the calculated ones too, as `q` and `sparql` do,
   applying optional filters `{:relation str :kind str :limit n}`."
  ([db] (graph-from-db db {}))
  ([db {:keys [relation kind limit] :or {limit 300}}]
   (let [g (graph-db/db->graph db {:calculated? true})
         all-nodes (:nodes g)
         all-edges (:edges g)
         rel-names (vec (sort (distinct (map :type all-edges))))
         kind-counts (frequencies (map (comp :type val) all-nodes))
         filtered-edges (cond->> all-edges
                          (and (string? relation) (not (str/blank? relation)))
                          (filter #(= relation (:type %)))

                          (and (string? kind) (not (str/blank? kind)))
                          (filter #(or (= kind (get-in all-nodes [(:from %) :type]))
                                       (= kind (get-in all-nodes [(:to %) :type])))))
         capped-edges (vec (take (max 1 (long (or limit 300))) filtered-edges))
         edge-node-ids (into #{} (mapcat (juxt :from :to)) capped-edges)
         ;; A filter's answer is empty when nothing matches it: `--relation` that no edge has used
         ;; to answer every node with no edges (`graph-node-link` fixed the same thing, 2026-12-14).
         rel? (and (string? relation) (not (str/blank? relation)))
         kind? (and (string? kind) (not (str/blank? kind)))
         filtered-nodes (cond
                          (seq capped-edges)
                          (select-keys all-nodes edge-node-ids)

                          kind?
                          (into {} (filter #(= kind (:type (val %)))) all-nodes)

                          rel?
                          {}

                          :else
                          (into {} (take (max 1 (long (or limit 300)))) all-nodes))
         node-list (->> filtered-nodes
                        (map (fn [[id {:keys [type semantics facets]}]]
                               {:id id
                                :label (node-label id {:type type :semantics semantics})
                                :kind type
                                :semantics semantics
                                :types (vec (or (:types facets) []))}))
                        (sort-by :id)
                        vec)
         edge-list (mapv (fn [e]
                           {:id (or (get-in e [:metadata :id])
                                    (str (:from e) "->" (:type e) "->" (:to e)))
                            :source (:from e)
                            :target (:to e)
                            :relation (:type e)
                            :context (get-in e [:metadata :context])
                            :at (get-in e [:metadata :at])})
                         capped-edges)]
     {:nodes node-list
      :edges edge-list
      :stats {:nodes (count all-nodes)
              :edges (count all-edges)
              :returned-nodes (count node-list)
              :returned-edges (count edge-list)
              :relations rel-names
              :kinds (into {} (map (fn [[k v]] [(str k) v])) kind-counts)}})))

(defn- walked-relations
  "The relations an analysis walks from SDK `opts`: `:relations` (a
   collection, or \"*\" for all), else `[:relation]`, else nil (the authored ones)."
  [opts]
  (let [{:keys [relations relation]} opts]
    (cond
      (= "*" relations) "*"
      (some? relations) (mapv str relations)
      (some? relation) [(str relation)]
      :else nil)))

(defn- graph-components
  "`{:components :isolated}` of graph `g` under SDK `opts`."
  [g opts]
  (let [rels (walked-relations opts)
        tys (some->> (:node-types opts) (mapv str))]
    {:components (analysis-impl/components g :relations rels :node-types tys)
     :isolated (analysis-impl/isolated g :relations rels :node-types tys)}))

(def ^:private catalog
  [{:name "graph-data"
    :signature "(graph-data) | (graph-data {:relation r :kind k :limit n})"
    :category "graph"
    :read-only true
    :doc "Project the live Kernel DB onto graph {:nodes :edges :stats} for visualization and analytics."
    :example "(graph-data {:limit 100})"}
   {:name "graph-cycles"
    :signature "(graph-cycles) | (graph-cycles {:relation r :limit n})"
    :category "graph"
    :read-only true
    :doc "Detect simple directed cycles in the Kernel DB graph."
    :example "(graph-cycles)"}
   {:name "graph-neighborhood"
    :signature "(graph-neighborhood id) | (graph-neighborhood id {:depth n :direction \"both\"})"
    :category "graph"
    :read-only true
    :doc "Return reachable node IDs around id within depth hops."
    :example "(graph-neighborhood \"term:KernelDocstring\" {:depth 2})"}
   {:name "graph-central"
    :signature "(graph-central) | (graph-central {:metric \"pagerank\" :limit n})"
    :category "graph"
    :read-only true
    :doc "Rank central nodes in the Kernel DB graph using pagerank, degree, in_degree, out_degree, or betweenness."
    :example "(graph-central {:metric \"degree\" :limit 10})"}
   {:name "graph-path"
    :signature "(graph-path from to) | (graph-path from to {:directed true :relations [r]})"
    :category "graph"
    :read-only true
    :doc "Shortest path [from ... to] between two node ids of the Kernel DB graph, or nil (sldb graph_path). Undirected unless :directed; walks the authored relations unless :relations (or :relation) names others, \"*\" for all."
    :example "(graph-path \"term:A\" \"term:B\")"}
   {:name "graph-order"
    :signature "(graph-order) | (graph-order {:relations [r]})"
    :category "graph"
    :read-only true
    :doc "Dependency layers of the Kernel DB graph (sldb graph_order): first the nodes pointing at nothing, then those pointing only at earlier layers. Fails with graph/cycle when the relations walked are not acyclic."
    :example "(graph-order {:relation \"requires-ns\"})"}
   {:name "graph-components"
    :signature "(graph-components) | (graph-components {:relations [r] :node-types [t]})"
    :category "graph"
    :read-only true
    :doc "Weakly connected components (largest first) and isolated nodes of the Kernel DB graph (sldb graph_components): {:components [[id ...] ...] :isolated [id ...]}."
    :example "(graph-components)"}
   {:name "graph-similar"
    :signature "(graph-similar id) | (graph-similar id {:relations [r] :limit n :node-types [t]})"
    :category "graph"
    :read-only true
    :doc "Nodes that share targets with id along the relations walked (default the authored ones), as [[id shared-count] ...], most shared first (sldb graph_similar)."
    :example "(graph-similar \"term:A\" {:relation \"isa\"})"}])

(defn- fns
  "The functions of the `graph` group over the session context."
  [{:keys [session-box]}]
  (let [current-db #(session/box-db session-box)]
      {'graph-data
       (fn
         ([] (graph-from-db (current-db) {}))
         ([opts] (graph-from-db (current-db) (or opts {}))))

       'graph-node-link
       (fn
         ([]
          (io/to-node-link (graph-db/db->graph (current-db))))
         ([opts]
          ;; With `:relation` the answer is that relation's links **and the nodes they touch**: keeping
          ;; every node of the graph left orphans behind (a filter by an unknown relation answered with
          ;; nodes and no links, 2026-12-14).
          (io/to-node-link
           (let [g (graph-db/db->graph (current-db))
                 rels (when (:relation opts) #{(:relation opts)})]
             (if (seq rels)
               (let [edges (filterv #(contains? rels (:type %)) (:edges g))
                     touched (into #{} (mapcat (juxt :from :to)) edges)]
                 (-> g
                     (assoc :edges edges)
                     (update :nodes #(into {} (filter (fn [[id _]] (contains? touched id))) %))))
               g)))))

       'graph-cycles
       (fn
         ([] (analysis/cycles (graph-db/db->graph (current-db))))
         ([opts] (let [{:keys [relation limit]} opts
                       rels (when relation [relation])]
                   (analysis/cycles (graph-db/db->graph (current-db))
                                    :relations rels
                                    :limit (or limit 20)))))

       'graph-neighborhood
       (fn
         ([id] (vec (sort (graph-db/neighborhood-by-direction (graph-db/db->graph (current-db)) [(str id)] 1 "both"))))
         ([id opts]
          (let [{:keys [depth direction relations]} opts]
            (vec (sort (graph-db/neighborhood-by-direction
                        (graph-db/db->graph (current-db))
                        [(str id)]
                        (or depth 1)
                        (or direction "both")
                        :types (when relations (set relations))))))))

       'graph-central
       (fn
         ([] (analysis-impl/central (graph-db/db->graph (current-db))))
         ([opts]
          (let [{:keys [metric limit relation]} opts]
            (analysis-impl/central (graph-db/db->graph (current-db))
                              :kind (or metric "pagerank")
                              :relations (when relation [relation])
                              :limit (or limit 20)))))

       'graph-path
       (fn
         ([from to] (analysis/path-between (graph-db/db->graph (current-db)) (str from) (str to)))
         ([from to opts]
          (analysis/path-between (graph-db/db->graph (current-db)) (str from) (str to)
                                 :relations (walked-relations opts)
                                 :directed (boolean (:directed opts)))))

       'graph-order
       (fn
         ([] (analysis-impl/layers (graph-db/db->graph (current-db))))
         ([opts] (analysis-impl/layers (graph-db/db->graph (current-db)) :relations (walked-relations opts))))

       'graph-components
       (fn
         ([] (graph-components (graph-db/db->graph (current-db)) {}))
         ([opts] (graph-components (graph-db/db->graph (current-db)) (or opts {}))))

       'graph-similar
       (fn
         ([id] (analysis-impl/similar-to (graph-db/db->graph (current-db)) (str id) :relations nil))
         ([id opts]
          (analysis-impl/similar-to (graph-db/db->graph (current-db)) (str id)
                               :relations (walked-relations opts)
                               :limit (or (:limit opts) 10)
                               :node-types (some->> (:node-types opts) (mapv str)))))}))

(def group
  "The `graph` functions of the SDK: `{:name :catalog :fns}`."
  {:name "graph"
   :catalog catalog
   :fns fns})
