(ns kimun.plugins.graph-db
  "Ring 3 adapter projecting governed propositions and `kimun.kernel.db` values
   onto `kimun.graph.model` so graph analyses (`cycles`, `path`, `neighborhood`,
   `components`, `central`, `isolated`, `order`, `similar`, `export`) operate
   directly on governed knowledge graphs without requiring a `.kimun` store."
  (:require [kimun.graph.model :as m]
            [kimun.graph.store :as gs]
            [kimun.kernel.ref :as ref]
            [kimun.kernel.types :as types]))

(defn node->ref
  "The `kimun.kernel.ref` map of a normalized proposition endpoint `node`, or
   nil for a literal (which has no reference class)."
  [node]
  (when (map? node)
    (cond
      (contains? node :term) {:kind :term :name (:term node)}
      (contains? node :anchor) (let [{:keys [path locator]} (:anchor node)]
                                 {:kind :anchor :path path :locator (vec locator)})
      (contains? node :files) {:kind :files :pattern (:files node)}
      (contains? node :generated) {:kind :generated :path (get-in node [:generated :path])}
      (contains? node :proposition) {:kind :proposition :id (:proposition node)}
      :else nil)))

(defn node-id
  "Maps a normalized proposition endpoint node to a stable graph node ID: its
   canonical `kimun.kernel.ref` string, or `lit:<edn>` for a literal."
  [node]
  (if-let [r (node->ref node)]
    (ref/render r)
    (str "lit:" (pr-str node))))

(defn- node-attrs
  "Builds canonical `{:type :semantics :facets}` attributes for proposition `node`."
  [node bound-types]
  (let [k (types/node-kind node)
        base-semantics (case k
                         :term {:term (:term node) :ancestors (types/ancestors-of (:term node))}
                         :anchor {:path (get-in node [:anchor :path]) :locator (vec (or (get-in node [:anchor :locator]) []))}
                         :files {:pattern (:files node)}
                         :generated {:path (get-in node [:generated :path])}
                         :proposition {:id (:proposition node)}
                         :literal {:value node}
                         {})]
    {:type (name k)
     :semantics base-semantics
     :facets (cond-> {}
               (seq bound-types) (assoc :types (vec (sort bound-types))))}))

(defn propositions->graph
  "Projects a sequence of evaluated/read `propositions` onto a canonical
   `kimun.graph.model` graph. Optional `opts` map accepts `:type-bindings`
   (as returned by `kernel.db/typed-nodes`) to attach `:facets {:types [...]}`.
   Each edge's `:metadata` carries the proposition's `:id`, `:context`, `:at`,
   `:how` and `:by` (the ones it has)."
  ([propositions] (propositions->graph propositions {}))
  ([propositions {:keys [type-bindings]}]
   (let [by-id (reduce (fn [acc {:keys [target type]}]
                         (update acc (node-id target) (fnil conj #{}) type))
                       {}
                       type-bindings)
         nodes (reduce (fn [m p]
                         (let [a (:a p)
                               b (:b p)
                               aid (node-id a)
                               bid (node-id b)]
                           (-> m
                               (assoc aid (node-attrs a (get by-id aid)))
                               (assoc bid (node-attrs b (get by-id bid))))))
                       (into {}
                             (for [{:keys [target]} type-bindings
                                   :let [nid (node-id target)]]
                               [nid (node-attrs target (get by-id nid))]))
                       propositions)
         edges (mapv (fn [p]
                       {:from (node-id (:a p))
                        :to (node-id (:b p))
                        :type (:r p)
                        :metadata (cond-> {:id (:id p)}
                                    (:context p) (assoc :context (:context p))
                                    (:at p) (assoc :at (:at p))
                                    (:how p) (assoc :how (:how p))
                                    (:by p) (assoc :by (:by p)))})
                     propositions)]
     (gs/canonical (m/graph nodes edges)))))

(defn db->graph
  "Projects a `kimun.kernel.db` database value (its `:propositions` and
   `:type-bindings`) onto a canonical `kimun.graph.model` graph."
  [db]
  (propositions->graph (:propositions db)
                       {:type-bindings (vals (:type-bindings db))}))
