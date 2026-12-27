(ns kimun.notation.spec-diff
  "What one specIR spec says that another does not. A spec is read into facts
   (the diagram's own fields, the nodes by their spec id and the relations as
   `[from relation to]`), each with every field written on it, so a field the
   export learns to write is compared without listing it here. Reads the four
   types kimun exports: `state`, `component`, `class` and `activity`.

   Spellings and defaults that say the same spec are made one first:
   `on`/`event` and `guard`/`cond` of a transition, the `kind` `core` of a
   component node, the `relation` `uses` of its edge and `final` false of a
   state; and what the export writes when a spec leaves it out, the title as the
   `entity` of a state diagram and the id as the label of a state or component
   node."
  (:require [clj-yaml.core :as yaml]
            [clojure.set :as set]
            [kimun.kernel.interface.err :as err]))

(defn parse
  "The spec map (string keys) of YAML `text`. Raises `:export/unreadable` when
   it is not YAML or not a map with a `data` map."
  [text]
  (let [m (err/rescue-any (fn [e] (err/raise :export/unreadable (str "the spec is not YAML: " (ex-message e)) {}))
                          (yaml/parse-string (str text) :keywords false))]
    (when-not (and (map? m) (map? (get m "data")))
      (err/raise :export/unreadable "the spec is not a YAML map with a `data` map" {}))
    m))

(defn- present
  "`m` without the fields that say nothing (nil or an empty collection)."
  [m]
  (into {} (remove (fn [[_ v]] (or (nil? v) (and (coll? v) (empty? v))))) m))

(defn- renamed
  "`m` with the value of `alias` under `k`, when `k` is not there."
  [m alias k]
  (if (and (contains? m alias) (not (contains? m k)))
    (-> m (assoc k (get m alias)) (dissoc alias))
    m))

(defn- contains-edges
  "The `contains` relations of `[id entry]` pairs `entries`."
  [entries]
  (for [[id e] entries
        child (get e "contains")]
    [[(str id) "contains" (str child)] {}]))

(defn- node
  "`[id fields]` of node `entry`, without the `dropped` keys."
  [id entry dropped]
  [(str id) (present (apply dissoc entry dropped))])

(defmulti ^:private read-data
  "`{:nodes [[id fields]] :edges [[triple fields]] :collections [key]}` of the
   `data` of a spec of `type`."
  (fn [type _data] type))

(defmethod read-data "state" [_ data]
  (let [states (get data "states")]
    {:collections ["states" "transitions"]
     :nodes (for [s states] (node (get s "id") (merge {"final" false "label" (str (get s "id"))} s) ["id" "contains"]))
     :edges (concat (for [t (get data "transitions")
                          :let [t (-> t (renamed "on" "event") (renamed "guard" "cond"))]]
                      [[(str (get t "from")) (str (get t "event")) (str (get t "to"))]
                       (present (dissoc t "from" "event" "to"))])
                    (contains-edges (map (juxt #(get % "id") identity) states)))}))

(defmethod read-data "component" [_ data]
  (let [nodes (get data "nodes")]
    {:collections ["nodes" "edges"]
     :nodes (for [[id e] nodes] (node id (merge {"kind" "core" "label" (str id)} e) ["contains"]))
     :edges (concat (for [e (get data "edges")]
                      [[(str (get e "from")) (str (get e "relation" "uses")) (str (get e "to"))]
                       (present (dissoc e "from" "relation" "to"))])
                    (contains-edges nodes))}))

(defmethod read-data "class" [_ data]
  {:collections ["classes" "relations"]
   :nodes (for [[id e] (get data "classes")] (node id e []))
   :edges (for [r (get data "relations")
                :let [k (if (get r "label") "label" "relation")]]
            [[(str (get r "from")) (str (get r k)) (str (get r "to"))]
             (present (dissoc r "from" "to" k))])})

(defmethod read-data "activity" [_ data]
  (let [steps (get data "steps")]
    {:collections ["steps"]
     :nodes (for [[id s] steps] (node id s ["next" "branches"]))
     :edges (concat (for [[id s] steps :when (get s "next")]
                      [[(str id) "next" (str (get s "next"))] {}])
                    (for [[id s] steps
                          [k target] (get s "branches")]
                      [[(str id) (str k) (str target)] {}]))}))

(defmethod read-data :default [type _]
  (err/raise :export/unsupported (str "cannot compare a spec of type `" type "`") {:type type}))

(defn facts
  "`{:diagram fields :nodes [[id fields]] :edges [[[from relation to] fields]]}`
   of spec map `spec`; the diagram's fields are those of the header and, as
   `data.<key>`, those of `data` other than its nodes and relations."
  [spec]
  (let [data (cond->> (get spec "data")
               (= "state" (str (get spec "type"))) (merge {"entity" (get spec "title" (get spec "id"))}))
        {:keys [nodes edges collections]} (read-data (str (get spec "type")) data)]
    {:diagram (present (merge (dissoc spec "data" "type")
                              (update-keys (apply dissoc data collections) #(str "data." %))))
     :nodes (vec nodes)
     :edges (vec edges)}))

(defn- field-diff
  "The differences of the fields `a` (spec) and `b` (view) of entity `where`."
  [where a b]
  (let [only (fn [m other] (vec (for [k (sort (set/difference (set (keys m)) (set (keys other))))]
                                  (assoc where :field k :value (get m k)))))]
    {:only-in-spec (only a b)
     :only-in-view (only b a)
     :changed (vec (for [k (sort (set/intersection (set (keys a)) (set (keys b))))
                         :when (not= (get a k) (get b k))]
                     (assoc where :field k :spec (get a k) :view (get b k))))}))

(defn- without
  "`xs` minus one occurrence of each of `ys`, in order."
  [xs ys]
  (reduce (fn [acc y]
            (let [[before [hit & after]] (split-with #(not= y %) acc)]
              (if hit (vec (concat before after)) acc)))
          (vec xs) ys))

(defn- entity-diff
  "Compares the `[key fields]` entries `a` (spec) and `b` (view), matched by key
   (`where` turns a key into what names it); several under one key pair first
   with their equal, then in order."
  [where a b]
  (let [by-key (fn [xs] (reduce (fn [m [k f]] (update m k (fnil conj []) f)) {} xs))
        in-a (by-key a)
        in-b (by-key b)]
    (reduce (fn [acc k]
              (let [xs (without (in-a k []) (in-b k []))
                    ys (without (in-b k []) (in-a k []))
                    n (min (count xs) (count ys))
                    diffs (map #(field-diff (where k) %1 %2) xs ys)]
                (-> acc
                    (update :spec-only into (repeat (- (count xs) n) k))
                    (update :view-only into (repeat (- (count ys) n) k))
                    (update :fields #(merge-with into % (apply merge-with into {} diffs))))))
            {:spec-only [] :view-only [] :fields {}}
            (distinct (map first (concat a b))))))

(defn diff
  "What spec map `spec` and spec map `view` of the same type say differently:
   `{:only-in-spec {:nodes [id] :edges [[from relation to]] :fields [entry]}
     :only-in-view {…} :changed [{… :field :spec :view}] :same? bool}`. A field
   entry names its `:node`, its `:edge` or `:diagram` true."
  [spec view]
  (let [a (facts spec)
        b (facts view)
        diagram (field-diff {:diagram true} (:diagram a) (:diagram b))
        nodes (entity-diff (fn [id] {:node id}) (:nodes a) (:nodes b))
        edges (entity-diff (fn [e] {:edge e}) (:edges a) (:edges b))
        fields (fn [k] (vec (concat (k diagram) (k (:fields nodes)) (k (:fields edges)))))
        out {:only-in-spec {:nodes (:spec-only nodes) :edges (:spec-only edges) :fields (fields :only-in-spec)}
             :only-in-view {:nodes (:view-only nodes) :edges (:view-only edges) :fields (fields :only-in-view)}
             :changed (fields :changed)}]
    (assoc out :same? (and (every? empty? (vals (:only-in-spec out)))
                           (every? empty? (vals (:only-in-view out)))
                           (empty? (:changed out))))))
