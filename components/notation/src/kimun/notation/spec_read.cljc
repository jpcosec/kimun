(ns kimun.notation.spec-read
  "Reading back a specIR spec YAML (the way back of
   `kimun.notation.spec-export`, docs/v2/principios.md principle 2): what
   nodes and which `[from relation to]` pairs the spec says, by the spec ids.
   Four spec types are read, the four kimun exports:

   - `state`: the `id` of each of `states`; each transition is `[from event
     to]` and each `contains` of a state is `[state \"contains\" child]`. It
     also answers `:finals`, the ids of the final states, and `:conds`, the
     `[from event to cond]` of the transitions with a cond;
   - `component`: the keys of `nodes`; each edge is `[from relation to]` and
     each `contains` of a node is `[node \"contains\" child]`;
   - `class`: the keys of `classes`; each relation is `[from label to]`, or
     `[from relation to]` when it has no label (the export writes the label
     only when the kimun relation is not the UML kind);
   - `activity`: the keys of `steps`; a `next` is `[step \"next\" target]`
     and each entry of `branches` is `[step key target]`.

   Every type answers `:labels` and `:kinds` of the nodes that say them (`final`
   is the kind of a final state); `component` and `class` answer as
   `:line-labels` the `[from to label]` of their labelled lines, and `class` as
   `:relations` every `[from relation to]`, labelled or not.

   Raises `:export/unreadable` when the text is not YAML or not a map, and
   `:export/unsupported` on another type."
  (:require [clj-yaml.core :as yaml]
            [kimun.kernel.interface.err :as err]))

(defn- contains-pairs
  "`[parent \"contains\" child]` for every child of the `contains` list of
   each `[id entry]` of `entries`."
  [entries]
  (for [[id e] entries
        child (get e "contains")]
    [(str id) "contains" (str child)]))

(defn- by-id
  "`{id value}` of key `k` for the `[id entry]` of `entries` that have it."
  [k entries]
  (into {} (for [[id e] entries :when (some? (get e k))] [(str id) (str (get e k))])))

(defn- line-labels
  "The `[from to label]` of the `lines` with a label."
  [lines]
  (set (for [l lines :when (get l "label")]
         [(str (get l "from")) (str (get l "to")) (str (get l "label"))])))

(defn- read-state [data]
  (let [states (map (juxt #(get % "id") identity) (get data "states"))
        finals (set (for [[id s] states :when (get s "final")] (str id)))]
    {:nodes (set (map (comp str first) states))
     :labels (by-id "label" states)
     :kinds (zipmap finals (repeat "final"))
     :finals finals
     :conds (set (for [t (get data "transitions") :when (get t "cond")]
                   [(str (get t "from")) (str (get t "event")) (str (get t "to")) (str (get t "cond"))]))
     :edges (set (concat (for [t (get data "transitions")]
                           [(str (get t "from")) (str (get t "event")) (str (get t "to"))])
                         (contains-pairs states)))}))

(defn- read-component [data]
  (let [nodes (get data "nodes")]
    {:nodes (set (map str (keys nodes)))
     :labels (by-id "label" nodes)
     :kinds (by-id "kind" nodes)
     :line-labels (line-labels (get data "edges"))
     :edges (set (concat (for [e (get data "edges")]
                           [(str (get e "from")) (str (get e "relation")) (str (get e "to"))])
                         (contains-pairs nodes)))}))

(defn- read-class [data]
  (let [classes (get data "classes")
        relations (get data "relations")]
    {:nodes (set (map str (keys classes)))
     :labels (by-id "label" classes)
     :kinds (by-id "kind" classes)
     :line-labels (line-labels relations)
     :relations (set (for [r relations]
                       [(str (get r "from")) (str (get r "relation")) (str (get r "to"))]))
     :edges (set (for [r relations]
                   [(str (get r "from")) (str (or (get r "label") (get r "relation"))) (str (get r "to"))]))}))

(defn- read-activity [data]
  (let [steps (get data "steps")]
    {:nodes (set (map str (keys steps)))
     :labels (by-id "label" steps)
     :kinds (by-id "kind" steps)
     :edges (set (concat (for [[id s] steps :when (get s "next")]
                           [(str id) "next" (str (get s "next"))])
                         (for [[id s] steps
                               [k target] (get s "branches")]
                           [(str id) (str k) (str target)])))}))

(defn read-spec
  "`{:id :type :nodes #{spec-id} :edges #{[from relation to]} :labels {spec-id
   label} :kinds {spec-id kind}}` of specIR spec YAML `text`, plus what its type
   adds (see the namespace docstring)."
  [text]
  (let [m (err/rescue-any (fn [e] (err/raise :export/unreadable (str "the spec is not YAML: " (ex-message e)) {}))
                          (yaml/parse-string (str text) :keywords false))
        _ (when-not (map? m) (err/raise :export/unreadable "the spec is not a YAML map" {}))
        type (str (get m "type"))
        data (get m "data")
        read (case type
               "state" read-state
               "component" read-component
               "class" read-class
               "activity" read-activity
               (err/raise :export/unsupported (str "cannot read back a spec of type `" type "`") {:type type}))]
    (assoc (read data) :id (get m "id") :type type)))
