(ns kimun.notation.spec-export
  "Export of a drawn view to a specIR spec YAML
   (docs/v2/drafts/diseno-vistas-y-grafo.md §3.4): kimun does not reimplement
   the PlantUML, Mermaid, BPMN or D2 renderers, it writes the spec that
   specIR and sldb render, valid for `sldb notations validate`.

   The input is the output of `kimun.notation.notation/resolve-view` (the
   contract's §11). Four notations map to a spec type: `statechart` ->
   `state`, `uml-class` -> `class`, `component` -> `component` and
   `activity` -> `activity`; any other is `:export/unsupported`. A state
   machine (`vocab.scxml`) is exported from its data, not from a drawn view:
   `machine-view` gives it the shape the writer and the way back take. The shapes
   follow sldb's `models/notation/diagram_specs`: `{id title type version
   data}` with `version` the string \"1\". What the spec says of a node and of a
   line is what the drawing knows: the label of the glyph (over the declared
   title), the kind of a glyph other than the default, and the note of a line
   (the title declared on its proposition). The id of a node in the spec is its
   ref, or its `:local-id` when it has one, with every non-alphanumeric
   character turned into `_` (a leading `_`
   when it would start with a digit, as class identifiers require), and
   `_2`, `_3`… on collisions in node order. Nest links (containment) become
   `contains` in `state` and `component` and are dropped in `class` and
   `activity`. The YAML is block style with every scalar double-quoted, so a
   key such as `on` or a value such as `yes` stays a string."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.ref :as ref]))

(def spec-types
  "Notation id -> specIR spec type, for the notations that export."
  {"statechart" "state" "uml-class" "class" "component" "component" "activity" "activity"})

(def default-id
  "The spec id when the view is not a declared view (or its name sanitizes
   to nothing)."
  "kimun-view")

(def spec-version
  "The `version` of every exported spec (sldb requires a string)."
  "1")

(defn spec-type
  "The specIR type notation `nid` exports to; raises `:export/unsupported`
   with data `{:notation nid}` when it has none."
  [nid]
  (or (get spec-types (str nid))
      (err/raise :export/unsupported
                 (str "notation `" nid "` has no specIR spec type; exportable: "
                      (str/join ", " (sort (keys spec-types))))
                 {:notation (str nid)})))

(defn spec-id
  "The spec id of view name `view-name`: lower case, every character outside
   `[a-z0-9-]` turned into `-`, repeated `-` collapsed and the ends trimmed;
   `default-id` when nil or nothing is left."
  [view-name]
  (let [s (-> (str/lower-case (str view-name))
              (str/replace #"[^a-z0-9-]" "-")
              (str/replace #"-+" "-")
              (str/replace #"^-|-$" ""))]
    (if (str/blank? s) default-id s)))

(defn- ids-of
  "`{id spec-id}` for `nodes` in order: the `:local-id` of each, or its `:id`,
   with every non-alphanumeric character turned into `_` (prefixed with `_` when
   it starts with a digit); a later node whose spec id is taken gets `_2`, `_3`…"
  [nodes]
  (loop [[n & more :as ns] (seq nodes) taken #{} acc {}]
    (if-not ns
      acc
      (let [own (str (or (:local-id n) (:id n)))
            base (cond->> (str/replace own #"[^A-Za-z0-9]" "_")
                   (re-find #"^[0-9]" own) (str "_"))
            sid (if (contains? taken base)
                  (first (remove taken (map #(str base "_" %) (iterate inc 2))))
                  base)]
        (recur more (conj taken sid) (assoc acc (:id n) sid))))))

(defn node-ids
  "`{ref spec-id}` for `refs` in order (see `ids-of`)."
  [refs]
  (ids-of (map #(hash-map :id %) refs)))

;; ---------------------------------------------------------------------------
;; YAML

(def ^:private key-order
  "Known keys first, in this order; the rest (node ids) alphabetically."
  (into {} (map-indexed (fn [i k] [k i]))
        ["id" "title" "type" "version" "data"
         "entity" "initial" "start" "end" "direction"
         "states" "classes" "nodes" "steps" "transitions" "relations" "edges"
         "label" "kind" "from" "to" "event" "cond" "final" "relation" "next" "branches" "contains"]))

(defn- ordered-entries [m]
  (sort-by (fn [[k _]] [(get key-order (str k) Long/MAX_VALUE) (str k)]) m))

(defn- scalar [v]
  (cond (nil? v) "null"
        (boolean? v) (str v)
        (number? v) (str v)
        :else (json/generate-string (str v))))

(defn- yaml-lines
  "Block-style YAML lines of `v` at `indent` spaces."
  [v indent]
  (let [pad (apply str (repeat indent " "))]
    (cond
      (map? v)
      (mapcat (fn [[k x]]
                (cond
                  (and (coll? x) (empty? x)) [(str pad (scalar k) ": " (if (map? x) "{}" "[]"))]
                  (map? x) (cons (str pad (scalar k) ":") (yaml-lines x (+ indent 2)))
                  (sequential? x) (cons (str pad (scalar k) ":") (yaml-lines x (+ indent 2)))
                  :else [(str pad (scalar k) ": " (scalar x))]))
              (ordered-entries v))

      (sequential? v)
      (mapcat (fn [item]
                (if (and (coll? item) (seq item))
                  (let [[head & tail] (yaml-lines item (+ indent 2))]
                    (cons (str pad "- " (subs head (+ indent 2))) tail))
                  [(str pad "- " (if (coll? item) (if (map? item) "{}" "[]") (scalar item)))]))
              v)

      :else [(str pad (scalar v))])))

(defn ->yaml
  "The YAML text of spec map `m` (string keys), ending in a newline."
  [m]
  (str (str/join "\n" (yaml-lines m 0)) "\n"))

;; ---------------------------------------------------------------------------
;; Mapping

(defn- suffix
  "What follows `<notation>.` in glyph or link id `x`."
  [nid x]
  (let [x (str x) p (str nid ".")]
    (if (str/starts-with? x p) (subs x (count p)) x)))

(defn- nest? [l] (= "nest" (:draw l)))

(def ^:private class-kinds #{"class" "interface" "abstract" "record" "protocol" "enum"})
(def ^:private class-relations #{"inheritance" "realization" "composition" "aggregation" "association" "dependency"})

(defn- label-of
  "The label of node `n`: what its glyph writes, else its title, else its id."
  [n]
  (let [l (str/trim (str (:label n "")))]
    (if (str/blank? l) (str (or (not-empty (str (:title n ""))) (:id n))) l)))

(defn- canonical [s]
  (err/rescue (fn [_] s) (ref/render (ref/parse s))))

(defn- note-of
  "The note declared on the line drawn as link `l`, or nil."
  [l]
  (get-in l [:data :notes]))

(defn- line-text
  "What the notation writes on link `l`, else its relation name: the event of
   a transition."
  [l]
  (or (not-empty (:label l)) (str (:relation_type l))))

(defn- branch-text
  "The key of the activity branch link `l` draws: its note (without the guard
   brackets of the drawing), else its relation name."
  [l]
  (or (note-of l) (str (:relation_type l))))

(defn- decided-kind
  "The kind the notation decided for node `n` of `r`: nil for the default glyph
   (the last one); else the function of its glyph when it is not that of the
   default, else, where the spec takes any kind (`component`) or the glyph is
   named after one (`class`), the glyph itself."
  [type r n]
  (let [glyphs (get-in r [:legend :glyphs])
        default (last glyphs)
        glyph (:glyph n)]
    (when (and default glyph (not= glyph (:glyph default)))
      (let [own (suffix (:notation r) glyph)
            f (not-empty (str (:function n)))
            f (when (not= f (:function default)) f)]
        (case type
          "component" (or f own)
          "class" (if (class-kinds own) own f)
          f)))))

(defn- final-node?
  "True when node `n` is drawn as a final state and can be one: no line leaves
   it and it contains nothing."
  [r ids kids lines n]
  (and (= "final" (decided-kind "state" r n))
       (not (seq (kids (ids (:id n)))))
       (not-any? #(= (:id n) (:source %)) lines)))

(defn- contains-map
  "`{parent-spec-id [child-spec-id …]}` from the nest links of `r`."
  [r ids]
  (reduce (fn [acc l]
            (if (and (ids (:source l)) (ids (:target l)))
              (update acc (ids (:source l)) (fnil conj []) (ids (:target l)))
              acc))
          {} (filter nest? (:links r))))

(defn- lines-of
  "The non-nest links of `r` whose two ends are nodes."
  [r ids]
  (filter #(and (not (nest? %)) (ids (:source %)) (ids (:target %))) (:links r)))

(defn- first-root
  "The spec id of `focus` when it is a node, else of the first node no line
   enters, else of the first node."
  [r ids lines focus]
  (let [entered (set (map :target lines))]
    (ids (or (when (and focus (ids focus)) focus)
             (first (remove entered (map :id (:nodes r))))
             (:id (first (:nodes r)))))))

(defn- top-level
  "`sid` or its outermost container, in `kids` (`{parent [child …]}`).

   A state diagram declares one initial, the diagram's, so it must be a state of the first
   level: a contained initial would leave its own region and the one above it without one.
   That is `sldb`'s committed rule (`notations validate`, `validate_state.py`:
   «Initial state '…' is contained by '…': each region has a single initial and the diagram
   initial must be a top-level state»), so the export climbs from the focus to the ancestor
   that rule accepts."
  [kids sid]
  (loop [cur sid seen #{}]
    (if (or (nil? cur) (contains? seen cur))
      sid
      (if-let [parent (some (fn [[p cs]] (when (some #{cur} cs) p)) kids)]
        (recur parent (conj seen cur))
        cur))))

(defn- state-data [r ids title focus]
  (let [kids (contains-map r ids)
        lines (lines-of r ids)]
    {"entity" title
     "initial" (top-level kids (first-root r ids lines focus))
     "states" (vec (for [n (:nodes r) :let [sid (ids (:id n))]]
                     (cond-> {"id" sid "label" (label-of n)}
                       (seq (kids sid)) (assoc "contains" (kids sid))
                       (final-node? r ids kids lines n) (assoc "final" true))))
     "transitions" (vec (for [l lines]
                          {"from" (ids (:source l)) "to" (ids (:target l)) "event" (line-text l)}))}))

;; ---------------------------------------------------------------------------
;; State machines

(defn- term-label [id]
  (ref/label (ref/parse id)))

(defn- title-of
  "The declared title of term `id` in `titles`, else its name."
  [titles id]
  (get titles (canonical id) (term-label id)))

(defn- not-carried
  "What machine `m` says and a `state` spec has no place for, as `[{:what
   relation :values […]}]` (`:transition` when it belongs to one): the binding
   to its nodes, the datamodel, every `assign`, a transition without target
   (written as a self-loop: the spec takes `internal` only out of a composite
   state) and whatever exceeds the one initial of the machine and the one target
   and cond of a transition."
  [m]
  (let [item (fn [what values & [extra]]
               (when (seq values) (merge {:what what :values (vec values)} extra)))]
    (vec (remove nil?
                 (concat
                  [(item "vocab.sh/targetClass" (:target-class m))
                   (item "vocab.sh/path" (:path m))
                   (item "vocab.scxml/datamodel" (:datamodel m))
                   (item "vocab.scxml/initial" (rest (:initial m)))]
                  (for [t (:transitions m)
                        x [(item "vocab.scxml/assign" (map :id (:assign t))
                                 {:transition (:id t)
                                  :locations (vec (distinct (mapcat :location (:assign t))))})
                           (item "vocab.scxml/target" (rest (:targets t)) {:transition (:id t)})
                           (item "vocab.scxml/type" (when (empty? (:targets t)) ["internal"]) {:transition (:id t)})
                           (item "vocab.scxml/cond" (rest (:conds t)) {:transition (:id t)})]]
                    x))))))

(defn machine-view
  "State machine `m` (as `kimun.scxml.interface/machine` answers) in the shape
   `view->spec` and `export-check` take, for notation `statechart`: its states
   and finals as `:nodes`, its transitions as `:links` (`:relation_type` the
   event descriptors, as SCXML writes them). `view` is the declared view name,
   or nil; `titles` (`kimun.views.views/declared-titles`) names the machine and
   its states and `local-ids` (`kimun.views.views/local-ids`) gives the id a
   state has inside its machine. Raises `:export/unsupported` for a machine without an initial
   state."
  ([m view] (machine-view m view {} {}))
  ([m view titles local-ids]
  (when-not (seq (:initial m))
    (err/raise :export/unsupported
               (str "machine " (:id m) " declares no initial state, which a state spec needs")
               {:machine (:id m)}))
  (let [finals (set (:finals m))]
    {:notation "statechart"
     :spec view
     :machine {:title (title-of titles (:id m))
               :entity (some-> (first (:target-class m)) term-label)
               :initial (first (:initial m))
               :not-carried (not-carried m)}
     :nodes (vec (for [s (distinct (concat (:states m) (:finals m)))]
                   (cond-> {:id s :label (title-of titles s)}
                     (get local-ids (canonical s)) (assoc :local-id (get local-ids (canonical s)))
                     (finals s) (assoc :final? true))))
     :links (vec (for [t (:transitions m)
                       :let [target (first (:targets t))]]
                   (cond-> {:source (:source t)
                            :target (or target (:source t))
                            :relation "vocab.scxml/transition"
                            :relation_type (str/join " " (:event t))
                            :doc (:id t)}
                     (seq (:conds t)) (assoc :cond (first (:conds t))))))
     :skipped []})))

(defn- machine-data
  "The `data` of the `state` spec of `r`, a `machine-view`."
  [{:keys [machine nodes] :as r} ids title]
  {"entity" (or (:entity machine) title)
   "initial" (or (ids (:initial machine))
                 (err/raise :export/unsupported
                            (str "the initial " (:initial machine) " is not a state of the machine")
                            {:initial (:initial machine)}))
   "states" (vec (for [n nodes]
                   (cond-> {"id" (ids (:id n)) "label" (:label n)}
                     (:final? n) (assoc "final" true))))
   "transitions" (vec (for [l (lines-of r ids)]
                        (cond-> {"from" (ids (:source l)) "to" (ids (:target l))}
                          (seq (:relation_type l)) (assoc "event" (:relation_type l))
                          (:cond l) (assoc "cond" (:cond l)))))})

(defn- component-data [r ids]
  (let [kids (contains-map r ids)]
    {"nodes" (into {} (for [n (:nodes r) :let [sid (ids (:id n))]]
                        [sid (cond-> {"label" (label-of n)
                                      "kind" (or (decided-kind "component" r n) (:declared-type n) "core")}
                               (seq (kids sid)) (assoc "contains" (kids sid)))]))
     "edges" (vec (for [l (lines-of r ids)]
                    (cond-> {"from" (ids (:source l)) "to" (ids (:target l)) "relation" (str (:relation_type l))}
                      (note-of l) (assoc "label" (note-of l)))))}))

(defn- class-label
  "`s` without the characters a class `Label` forbids (newlines, braces,
   backslash, double quote); nil when nothing is left."
  [s]
  (not-empty (str/trim (str/replace (str s) #"[\r\n{}\\\"]+" " "))))

(defn- reaches?
  "True when `to` reaches `from` through `parents` (adding `from -> to`
   would close a cycle)."
  [parents from to]
  (loop [seen #{} [x & more :as todo] [to]]
    (cond (empty? todo) false
          (= x from) true
          (seen x) (recur seen more)
          :else (recur (conj seen x) (concat more (get parents x))))))

(defn- class-data [r ids]
  (let [nid (:notation r)
        kinds (into {} (for [n (:nodes r) :let [k (decided-kind "class" r n)]]
                         [(ids (:id n)) (if (class-kinds k) k "class")]))
        rels (:rels
              (reduce (fn [{:keys [parents] :as acc} l]
                        (let [from (ids (:source l)) to (ids (:target l))
                              rt (str (:relation_type l))
                              k (let [k (suffix nid (:link l))] (if (class-relations k) k "association"))
                              k (cond
                                  (and (#{"inheritance" "realization"} k)
                                       (or (= from to) (reaches? parents from to))) "association"
                                  (and (= "realization" k) (not (#{"interface" "protocol"} (kinds to)))) "dependency"
                                  :else k)
                              label (class-label (if (= rt k) (note-of l) rt))]
                          (cond-> (update acc :rels conj (cond-> {"from" from "to" to "relation" k}
                                                           label (assoc "label" label)))
                            (#{"inheritance" "realization"} k) (update-in [:parents from] (fnil conj []) to))))
                      {:parents {} :rels []}
                      (lines-of r ids)))]
    {"classes" (into {} (for [n (:nodes r) :let [sid (ids (:id n))]]
                          [sid (cond-> {"kind" (kinds sid)}
                                 (class-label (label-of n)) (assoc "label" (class-label (label-of n))))]))
     "relations" rels}))

(defn- activity-data [r ids focus]
  (let [nid (:notation r)
        lines (lines-of r ids)
        by-source (group-by :source lines)
        end (first (remove (set (vals ids)) (cons "end" (map #(str "end_" %) (iterate inc 2)))))
        step (fn [n]
               (let [outs (by-source (:id n))
                     g (decided-kind "activity" r n)
                     nexts (filter #(= "next" (suffix nid (:link %))) outs)
                     nxt (first nexts)
                     branching (remove #{nxt} outs)
                     branches (:m (reduce (fn [{:keys [m]} l]
                                            (let [k (branch-text l)
                                                  k (first (remove #(contains? m %) (cons k (map #(str k " " %) (iterate inc 2)))))]
                                              {:m (assoc m k (ids (:target l)))}))
                                          {:m {}} branching))]
                 (cond-> {"label" (label-of n)
                          "kind" (cond (seq branches) "decision"
                                       (#{"decision" "merge"} g) g
                                       :else "action")}
                   nxt (assoc "next" (ids (:target nxt)))
                   (empty? outs) (assoc "next" end)
                   (seq branches) (assoc "branches" branches))))]
    {"start" (first-root r ids lines focus)
     "steps" (into {} (for [n (:nodes r)] [(ids (:id n)) (step n)]))
     "end" end}))

(defn view->spec
  "The specIR spec (a map with string keys) of `r`, a view drawn by
   `kimun.notation.notation/resolve-view`. `opts`: `:view` the declared view
   name (default: `(:spec r)` when it is a string), `:doc` its docstring and
   `:focus` the focus ref (default: the `:focus` of `(:spec r)`). The id is
   `(spec-id view)`; the title is the doc, else the label of the focus node,
   else the id. Raises `:export/unsupported` for a notation without a spec
   type and `:export/empty` for a view without nodes."
  ([r] (view->spec r {}))
  ([r {:keys [view doc focus]}]
   (let [type (spec-type (:notation r))
         view (or view (when (string? (:spec r)) (:spec r)))
         focus (some-> (or focus (when (map? (:spec r)) (:focus (:spec r)))) str canonical)
         _ (when (empty? (:nodes r))
             (err/raise :export/empty "the view has no nodes to export" {:notation (:notation r)}))
         ids (ids-of (:nodes r))
         id (spec-id view)
         focus-node (first (filter #(= focus (:id %)) (:nodes r)))
         title (or (not-empty (str/trim (str doc)))
                   (:title (:machine r))
                   (when focus-node (label-of focus-node))
                   id)]
     {"id" id
      "title" title
      "type" type
      "version" spec-version
      "data" (case type
               "state" (if (:machine r)
                         (machine-data r ids title)
                         (state-data r ids title focus))
               "component" (component-data r ids)
               "class" (class-data r ids)
               "activity" (activity-data r ids focus))})))

(defn view->yaml
  "The specIR spec YAML of drawn view `r` (see `view->spec`)."
  ([r] (view->yaml r {}))
  ([r opts] (->yaml (view->spec r opts))))

;; ---------------------------------------------------------------------------
;; The way back (docs/v2/principios.md, principle 2)

(defn- branch-of?
  "True when spec relation `s` names view relation `rt`: the same, or `rt`
   with the ` 2`, ` 3`… an activity adds to a repeated branch key."
  [rt s]
  (or (= rt s)
      (and (> (count s) (count rt))
           (= (str rt " ") (subs s 0 (inc (count rt))))
           (boolean (re-matches #"[0-9]+" (subs s (inc (count rt))))))))

(def nothing-lost
  "The `:lost` of a spec that left nothing out."
  {:nodes [] :edges [] :skipped []})

(defn- written
  "The name the spec of type `type` gives the line of link `l`."
  [type l]
  (case type
    "state" (line-text l)
    "activity" (if (= "next" (:relation_type l)) "next" (branch-text l))
    (str (:relation_type l))))

(defn- pair-of
  "The pair of `back` that stands for link `l`, or nil. Its name is the one the
   spec writes for it; a nest link also comes back as `contains`."
  [back ids l]
  (let [ends [(ids (:source l)) (ids (:target l))]
        rt (str (:relation_type l))
        text (written (:type back) l)]
    (some (fn [[from s to :as pair]]
            (when (and (= ends [from to])
                       (or (branch-of? text s)
                           ;; whatever its relation, a nest link reaches the spec as `contains`
                           (and (nest? l) (= "contains" s)))
                       (or (not (:cond l))
                           (contains? (:conds back) [from rt to (:cond l)])))
              pair))
          (concat (:edges back) (:relations back)))))

(defn- named-by-the-notation?
  "True when the link of the notation that drew `l` is the one of its very
   relation, not a wildcard nor an ancestor: the relation then says nothing the
   drawing did not."
  [r l]
  (some (fn [g] (and (= (:link g) (:link l))
                     (contains? #{(:relation l) (:relation_type l)} (:relation g))))
        (get-in r [:legend :links])))

(defn- what-the-lines-lost
  "`{:notes :relation-names}` of the lines of `r` that came back: the
   `[source relation target note]` whose note did not, and the `[source relation
   target]` whose event replaced a relation name the notation does not imply."
  [r back ids]
  (let [rows (for [l (:links r)
                   :let [pair (pair-of back ids l)]
                   :when pair]
               {:line [(:source l) (str (:relation l)) (:target l)]
                :note (when-let [note (note-of l)]
                        (when-not (or (str/includes? (str (second pair)) note)
                                      (contains? (:line-labels back)
                                                 [(ids (:source l)) (ids (:target l)) note]))
                          note))
                :renamed? (and (= "state" (:type back))
                               (not (nest? l))
                               (not (str/includes? (str (second pair)) (str (:relation_type l))))
                               (not (named-by-the-notation? r l)))})]
    {:notes (vec (for [{:keys [line note]} rows :when note] (conj line note)))
     :relation-names (vec (for [{:keys [line renamed?]} rows :when renamed?] line))}))

(defn- what-the-nodes-lost
  "`{:labels :kinds}` of the nodes of `r` that came back: the `[id label]` whose
   label did not and the `[id kind]` whose kind, as the notation decided it,
   did not."
  [r back ids]
  (let [nodes (filter #(contains? (set (:nodes back)) (ids (:id %))) (:nodes r))]
    {:labels (vec (for [n nodes
                        :when (and (contains? back :labels)
                                   (not= (label-of n) (get (:labels back) (ids (:id n)))))]
                    [(:id n) (label-of n)]))
     :kinds (vec (for [n nodes
                       :let [decided (decided-kind (:type back) r n)
                             declared (when (= "component" (:type back)) (:declared-type n))
                             there (get (:kinds back) (ids (:id n)))]
                       :when (or (and declared (not= there declared))
                                 (and decided (not= there decided) (not= there (suffix (:notation r) (:glyph n)))))]
                   [(:id n) (or declared decided)]))}))

(defn lost
  "What drawn view `r` has that the spec read back as `back` (as
   `kimun.notation.spec-read/read-spec` answers) does not: `{:nodes [view-id …]
   :edges [[source relation target] …]}` in view order, plus, only when there
   are any, `:labels [[id label]]`, `:kinds [[id kind]]`, `:notes [[source
   relation target note]]` and `:relation-names [[source relation target]]`.
   Nodes match by the spec id `ids-of` gives them; a link matches a pair with
   the spec ids of its two ends and the name the spec writes for it
   (`written`), source to target. A `:final?` node must come back final and a
   link with a `:cond` must come back with it."
  [r back]
  (let [ids (ids-of (:nodes r))
        spec-nodes (set (:nodes back))]
    (into {:nodes (vec (for [n (:nodes r)
                             :let [sid (ids (:id n))]
                             :when (or (not (contains? spec-nodes sid))
                                       (and (:final? n) (not (contains? (:finals back) sid))))]
                         (:id n)))
           :edges (vec (for [l (:links r)
                             :when (not (pair-of back ids l))]
                         [(:source l) (str (:relation l)) (:target l)]))}
          (filter (comp seq val))
          (merge (what-the-nodes-lost r back ids) (what-the-lines-lost r back ids)))))

(defn- relation-loss
  "What to say about the relations drawn view `r` has and its spec does not
   (`gone`, as `lost` answers, read back as `back`): nil when there are none,
   else `{:total? :message}`. `:total?` is true when the view shows relations
   of the graph (the lines the notation skipped and the links of an edge) and
   the spec keeps none of them; containment calculated from dotted names is not
   one of them, so losing only that is never total."
  [r gone back]
  (let [missing (concat (:edges gone) (:skipped gone))]
    (when (seq missing)
      (let [of-graph (filterv :doc (:links r))
            n (+ (count of-graph) (count (:skipped r)))
            total? (and (pos? n)
                        (= n (+ (count (:edges (lost (assoc r :links of-graph) back)))
                                (count (:skipped gone)))))]
        {:total? total?
         :message (str "the spec of notation `" (:notation r) "` "
                       (if total?
                         "keeps none of the relations of the view"
                         (str "lost " (count missing) " of the "
                              (+ (count (:links r)) (count (:skipped r))) " relations of the view"))
                       ": " (str/join ", " (map #(str "`" % "`") (sort (distinct (map second missing)))))
                       (when (seq (:skipped gone))
                         (str " (" (count (:skipped gone)) " the notation does not draw)"))
                       "; `export-check` lists them in `:lost`")}))))

(defn- loss
  "Everything to warn about the spec of `r` (`gone` its `:lost`): the view was
   cut at its limit, a machine says things a state spec cannot, and the
   relations of `relation-loss`. nil when there is nothing, else `{:total?
   :message}`."
  [r gone back]
  (let [relations (relation-loss r gone back)
        parts (remove nil?
                      [(when-let [{:keys [limit]} (:truncated gone)]
                         (str "the view was cut at its limit of " limit
                              " nodes: the spec does not carry the rest (raise `:limit` in the view)"))
                       (when (seq (:machine gone))
                         (str "a state spec cannot carry: "
                              (str/join ", " (map #(str "`" % "`") (sort (distinct (map :what (:machine gone))))))))
                       (when-let [ks (seq (filter gone [:labels :kinds :notes :relation-names]))]
                         (str "the spec does not carry: "
                              (str/join ", " (map #(str (count (gone %)) " " (name %)) ks))
                              "; `export-check` lists them in `:lost`"))
                       (:message relations)])]
    (when (seq parts)
      {:total? (boolean (:total? relations))
       :message (str/join "; " parts)})))

(defn refuse-total-loss!
  "Raises `:export/all-relations-lost` (data `{:lost …}`) when the
   `export-check` answer `checked` says the spec kept none of the relations
   of its view; else returns `checked`."
  [{:keys [loss lost] :as checked}]
  (if (:total? loss)
    (err/raise :export/all-relations-lost (:message loss) {:lost lost})
    checked))

(defn export-check
  "Exports drawn view `r` (`view->yaml` with `opts`), reads the YAML back
   with `read-spec` (`kimun.notation.spec-read/read-spec`, injected: this
   ring does not read YAML) and answers `{:yaml :projection {:rules
   :conserves :check :roundtrip :lost}}` plus the uniform
   Ring 3 keys `:data`, `:lost`, `:looked`, and `:empty-reason`, and `:loss`
   (see `loss`). `:lost` is `{:nodes :edges :skipped}`: what did not come back
   from the spec (`lost`) and, in `:skipped`, the `[source relation target]`
   the notation did not draw, so they never reached it; `:truncated {:limit n}`
   when the view was cut at its node limit, and, for a `machine-view`,
   `:machine`, what the machine says that a state spec cannot (`not-carried`). Only this function
   decides what was lost; it does not raise on it (`refuse-total-loss!`).
   `:conserves` is always `:part`: the spec keeps nodes and relations, not
   styles, markers nor notes, even when `:lost` is empty."
  [r opts read-spec]
  (let [yaml (view->yaml r opts)
        back (read-spec yaml)
        gone (cond-> (assoc (lost r back)
                            :skipped (mapv (juxt :source :relation :target) (:skipped r)))
               (get-in r [:looked :truncated]) (assoc :truncated {:limit (get-in r [:looked :limit])})
               (:machine r) (assoc :machine (get-in r [:machine :not-carried])))
        ncount (count (:nodes r))
        lcount (count (:links r))]
    {:yaml yaml
     :data yaml
     :lost gone
     :loss (loss r gone back)
     :looked {:notation (:notation r) :nodes ncount :links lcount}
     :empty-reason (when (zero? ncount) "sin-nodos")
     :projection {:rules (str "specIR " (spec-type (:notation r)) " desde la notación " (:notation r))
                  :conserves :part
                  :check :roundtrip
                  :lost gone}}))

(defn project-spec
  "Uniform Ring 3 SpecIR projection of drawn view `r` (handles empty views with
   `:empty-reason \"sin-nodos\"` rather than raising `:export/empty`)."
  [r opts read-spec]
  (let [ncount (count (:nodes r))
        lcount (count (:links r))
        nid (:notation r)]
    (if (zero? ncount)
      {:data nil
       :projection {:id 'kimun/spec-export
                    :rules (str "specIR " (spec-type nid) " desde la notación " nid)
                    :conserves :part
                    :check :roundtrip
                    :lost nothing-lost}
       :lost nothing-lost
       :looked {:notation nid :nodes 0 :links lcount}
       :empty-reason "sin-nodos"}
      (let [{:keys [yaml projection lost looked empty-reason]} (export-check r opts read-spec)]
        {:data yaml
         :projection (assoc projection :id 'kimun/spec-export)
         :lost lost
         :looked looked
         :empty-reason empty-reason}))))

(def projection-descriptor
  "Ring 3 executable projection descriptor for `kimun.notation.spec-export`."
  {:id 'kimun/spec-export
   :requires-ontologies []
   :rules "SpecIR YAML export from drawn notation view (`statechart`, `uml-class`, `component`, `activity`)"
   :keeps [:nodes :edges :direction :title]
   :project (fn [db {:keys [view notation drawn read-spec]}]
              (let [nid (or notation "statechart")
                    r (or drawn
                          {:notation nid
                           :spec (or view {:hierarchy "UI"})
                           :nodes (vec (for [n (distinct (mapcat (fn [p] [(:a p) (:b p)]) (:propositions db)))
                                             :when (and (map? n) (:term n))]
                                         {:id (:term n) :label (:term n) :kind "term"}))
                           :links (vec (for [p (:propositions db)
                                             :when (and (map? (:a p)) (:term (:a p))
                                                        (map? (:b p)) (:term (:b p)))]
                                         {:source (get-in p [:a :term])
                                          :target (get-in p [:b :term])
                                          :relation (:r p)
                                          :relation_type (:r p)}))})]
                (project-spec r (when (string? view) {:view view}) read-spec)))
   :read-back (fn [_db out {:keys [read-spec]}]
                (when (and read-spec (:data out))
                  (read-spec (:data out))))
   :check-roundtrip (fn [_db out {:keys [read-spec]}]
                      (if (or (nil? (:data out)) (nil? read-spec))
                        {:ok true :lost (:lost out)}
                        (let [back (read-spec (:data out))]
                          {:ok (and (map? back) (contains? back :nodes))
                           :lost (:lost out)})))})
