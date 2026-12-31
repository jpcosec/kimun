(ns kimun.views.views
  "Views as queries over the graph of a `kimun.graph.db`
   (docs/v2/drafts/diseno-vistas-y-grafo.md §3.2-3.3). A view spec chooses
   its nodes with exactly one of:

   - `{:focus ref :depth n :direction :out|:in|:both}`: the neighbourhood of
     a reference within `n` hops (default 1, both directions). A `doc:<path>`
     focus stands for the marking of that document: the anchor nodes whose
     path is exactly `<path>` are all at distance 0 (none: an empty answer);
   - `{:query datalog}`: the values of a kernel Datalog query that are node
     ids of the graph (the raw result goes in `:rows`);
   - `{:hierarchy prefix}`: every term named `prefix` or `prefix.…`.

   A `:query` spec may also declare `:standing true`: its Datalog then runs over only what
   stands (the same selection of `q` and `about` with `:standing true`, given by the
   `:standing-fn` of `opts`), and the answer says under `:not-in-force` how many statements
   were left out and why. A view that does not declare it answers as always.

   Around a focus, `:edges` chooses the edges: `\"tree\"` (the default) keeps
   only the traversal edges, those whose ends lie at consecutive distances
   from the focus, and counts the rest in `:hidden-edges`; `\"all\"` keeps
   every edge between kept nodes. Query and hierarchy views keep them all.

   `:relations` and `:types` (lists of strings) filter edges and nodes; a
   filter `a.b` accepts `a.b` and `a.b.c`. A relation filter without `/` is
   compared with the name of the relation after its namespace. `:limit`
   (default `default-limit`) caps the nodes, closest to the focus first and
   then by id. `view-data` answers JSON-friendly data: typed nodes, each with
   its `:parent` in the dotted hierarchy of its own name (a term) or of its
   first bound type in alphabetical order; edges with the dotted ancestors of
   their relation name; and the groups that stand for hierarchy levels that
   are not nodes of the result.

   Who said it (docs/v2/principios.md, principle 6 and «Nombres con puntos»):
   an edge carries the `:how` (a string) and `:by` of its proposition; what
   comes from dotted names is calculated, never declared, so a node whose
   `:parent` is the dotted ancestor of its name has `:parent-how
   \"calculated\"`, every group has `:how \"calculated\"` and an edge with
   `:relation-ancestors` has `:ancestors-how \"calculated\"`."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.graph-model.interface :as m]
            [kimun.graph.interface.db :as db]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.ref :as ref]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.support.interface.support :as support]))

(def default-limit
  "How many nodes a view returns when its spec has no `:limit`."
  200)

(defn relation-name
  "The name of relation `r` after its namespace: `\"ctx/a.b\"` -> `\"a.b\"`."
  [r]
  (let [r (str r)
        i (str/last-index-of r "/")]
    (if i (subs r (inc i)) r)))

(defn relation-ancestors
  "Dotted ancestors of the name of relation `r`, nearest first:
   `\"ctx/x.y.z\"` -> `[\"x.y\" \"x\"]`."
  ([r] (relation-ancestors hierarchy/empty-index r))
  ([hidx r]
   (hierarchy/ancestors hidx (relation-name r))))

(defn relation-matches?
  "True when `filters` is empty or relation `r` is one of them or a descendant
   under `hidx`; a filter with `/` is compared with the qualified name, one
   without it with the name after the namespace."
  ([filters r] (relation-matches? hierarchy/empty-index filters r))
  ([hidx filters r]
   (or (empty? filters)
       (boolean (some (fn [f]
                        (hierarchy/descends? hidx f false (if (str/includes? f "/") r (relation-name r))))
                      filters)))))

(defn- node-types
  "Sorted bound type names of graph node `attrs`."
  [attrs]
  (vec (sort (get-in attrs [:facets :types]))))

(defn- types-match?
  "True when `filters` is empty or some bound type of `attrs` matches one under `hidx`."
  [hidx filters attrs]
  (or (empty? filters)
      (boolean (some (fn [t] (some #(hierarchy/descends? hidx % false t) filters))
                     (node-types attrs)))))

(defn- lookup
  "The declared view named `view-name` of `db`, or `:view/unknown`."
  [db view-name]
  (or (get-in db [:views view-name])
      (err/raise :view/unknown (str "no view named `" view-name "` is declared")
                 {:view view-name})))

(defn- read-query
  "The Datalog query of a spec: `q` itself, or `q` read as EDN text."
  [spec]
  (let [q (:query spec)]
    (if (string? q)
      (err/rescue-any (fn [e] (err/raise :view/invalid (str "invalid view spec: :query is not EDN: " (ex-message e))
                                         {:spec spec}))
                      (edn/read-string q))
      q)))

(defn- walk
  "`{id distance}` of the nodes of `g` within `depth` hops of the `seeds`
   (all at distance 0) following `direction` over edges whose relation passes
   `rel-ok?`, entering only nodes that pass `node-ok?` (the seeds always
   enter)."
  [g seeds depth direction rel-ok? node-ok?]
  (let [adj (m/adjacency g)
        outs? (contains? #{:out :both} direction)
        ins? (contains? #{:in :both} direction)]
    (loop [frontier (vec seeds) dist (zipmap seeds (repeat 0)) level 0]
      (if (or (empty? frontier) (>= level depth))
        dist
        (let [fresh (->> (for [id frontier
                               [e other] (concat (when outs? (map (juxt identity :to) (get-in adj [:out id])))
                                                 (when ins? (map (juxt identity :from) (get-in adj [:in id]))))
                               :when (and (rel-ok? (:type e))
                                          (not (contains? dist other))
                                          (contains? (:nodes g) other)
                                          (node-ok? other))]
                           other)
                         distinct
                         sort
                         vec)]
          (recur fresh (into dist (map #(vector % (inc level))) fresh) (inc level)))))))

(defn- scalars
  "Every non-collection value inside `x`, depth first."
  [x]
  (remove coll? (tree-seq coll? seq x)))

(defn- json-rows
  "The raw query result `rows` with tuples as vectors, sorted when a collection."
  [rows]
  (if (coll? rows)
    (vec (sort-by pr-str (map #(if (coll? %) (vec %) %) rows)))
    rows))

(def ^:private origin-of
  "Where the thing a graph node kind names lives (as `resolve-ref`)."
  {"term" :own "proposition" :own "literal" :own
   "anchor" :source "files" :source "generated" :generated})

(defn- parent-name
  "The hierarchy name a node hangs from: the nearest ancestor of a term's own
   name under `hidx`, otherwise the first bound type in alphabetical order."
  [hidx attrs]
  (if (= "term" (:type attrs))
    (first (hierarchy/ancestors hidx (get-in attrs [:semantics :term])))
    (first (node-types attrs))))

(defn- place
  "`[parent-id group-prefix-or-nil]` of hierarchy name `pname` among the kept
   node ids `kept`: the term node when kept, else the group `group:<pname>`."
  [kept pname]
  (when pname
    (let [tid (ref/render {:kind :term :name pname})]
      (if (contains? kept tid)
        [tid nil]
        [(str "group:" pname) pname]))))

(defn- groups-for
  "The groups `{:id :label :parent :how}` for the prefixes `pending` and every
   ancestor group they need under `hidx`, sorted by id."
  [hidx kept pending]
  (loop [pending (set pending) done {}]
    (if-let [p (first pending)]
      (let [[pid gp] (place kept (first (hierarchy/ancestors hidx p)))]
        (recur (cond-> (disj pending p)
                 (and gp (not (contains? done gp))) (conj gp))
               (assoc done p {:id (str "group:" p)
                              :label (last (str/split p #"\."))
                              :parent pid
                              :how "calculated"})))
      (vec (sort-by :id (vals done))))))

(defn- dotted-parent?
  "True when the parent of graph node `attrs` comes from the hierarchy of its own
   name (a term with an ancestor under `hidx`), not from a bound type."
  [hidx attrs]
  (boolean (and (= "term" (:type attrs))
                (seq (hierarchy/ancestors hidx (get-in attrs [:semantics :term]))))))

(def title-relations
  "The relations that declare the title of a thing, in order of preference."
  ["vocab.skos/prefLabel" "vocab.rdfs/label" "vocab.dcterms/title"])

(defn- title-text
  "The text of the object of title edge `e` of graph `g`, or nil."
  [g e]
  (let [v (get-in g [:nodes (:to e) :semantics :value])
        text (if (map? v) (:literal v) v)]
    (when (and (string? text) (not (str/blank? text)))
      text)))

(def ^:private type-relations
  "The relation that declares the type of a thing as a text."
  ["vocab.dcterms/type"])

(defn- titles-of
  "`{node-id text}` from the edges of graph `g` under `relations` (default
   `title-relations`) whose object is a text, leaving out the propositions in
   `replaced`. The first relation wins, then an untagged text over a tagged one,
   then the language tag and the text."
  ([g replaced] (titles-of g replaced title-relations))
  ([g replaced relations]
  (let [rank (zipmap relations (range))
        found (for [e (:edges g)
                    :let [r (rank (:type e))
                          text (title-text g e)]
                    :when (and r
                               text
                               (not (contains? replaced (get-in e [:metadata :id]))))]
                [(:from e) [r (str (:lang (get-in g [:nodes (:to e) :semantics :value]))) text]])]
    (into {}
          (map (fn [[id rows]] [id (peek (first (sort (map second rows))))]))
          (group-by first found)))))

(defn- title-edges
  "The `[source relation id]` of the edges of `edges` (of graph `g`) that
   declare, under any of `title-relations`, the very text `titles` gives their
   source."
  [g titles edges]
  (set (for [e edges
             :when (and (some #{(:type e)} title-relations)
                        (= (title-text g e) (get titles (:from e) ::none)))]
         [(:from e) (:type e) (get-in e [:metadata :id])])))

(defn declared-titles
  "`{node-id title}` of every thing of `db` with a declared title
   (`title-relations`); a proposition is named by its `prop:<id>` reference."
  [db]
  (titles-of (m/db->graph db) (support/replaced-ids (:propositions db))))

(defn- local-ids-of
  "`{node-id text}` of the terms of graph `g` whose declared `dcterms/identifier`
   is the end of their dotted name (`door.open` identified as `open`): the id
   they have inside what holds them. `replaced` as in `titles-of`."
  [g replaced]
  (into {}
        (filter (fn [[id text]]
                  (some-> (get-in g [:nodes id :semantics :term]) str (str/ends-with? (str "." text)))))
        (titles-of g replaced ["vocab.dcterms/identifier"])))

(defn local-ids
  "`{node-id id}` of every term of `db` with an id of its own inside what holds
   it (`local-ids-of`)."
  [db]
  (local-ids-of (m/db->graph db) (support/replaced-ids (:propositions db))))

(defn- node-entry
  "The JSON-friendly node of `id` with graph `attrs` and parent `pid`, labelled
   by its declared `title` or else by its reference; a parent taken from the
   hierarchy of the name is marked `:parent-how \"calculated\"`. A type declared
   as a text (`dcterms/type`) is `:declared-type`: `:kind` stays that of the
   graph. `:local-id` is its id inside what holds it (`local-ids-of`)."
  [hidx id attrs pid title declared-type local-id]
  (cond->
  {:id id
   :parent-how (when (and pid (dotted-parent? hidx attrs)) "calculated")
   :kind (:type attrs)
   :label (or title
              (if (= "literal" (:type attrs))
                (str (get-in attrs [:semantics :value]))
                (ref/label (ref/parse id))))
   :types (node-types attrs)
   :parent pid
   :origin (get origin-of (:type attrs) :own)}
    declared-type (assoc :declared-type declared-type)
    local-id (assoc :local-id local-id)))

(defn- edge-entry
  "The JSON-friendly edge of graph edge `e`, with the `:how` (as a string) and
   `:by` of its proposition, as `:notes` the title declared on that proposition
   (`titles`) and, when its relation name has ancestors under `hidx`,
   `:ancestors-how \"calculated\"`."
  [hidx titles e]
  (let [ancestors (relation-ancestors hidx (:type e))
        how (get-in e [:metadata :how])
        ;; the edges that reify a proposition share its id but are not its line
        prop (some->> (get-in e [:metadata :id]) (str "prop:"))
        notes (when (not= prop (:from e)) (get titles prop))]
    (cond-> {:id (get-in e [:metadata :id])
             :source (:from e)
             :target (:to e)
             :relation (:type e)
             :relation-ancestors ancestors
             :context (get-in e [:metadata :context])
             :how (some-> how name)
             :by (get-in e [:metadata :by])}
      (seq ancestors) (assoc :ancestors-how "calculated")
      notes (assoc :notes notes))))

(defn- anchored-in
  "The sorted ids of the anchor nodes among `nodes` whose path is exactly `path`."
  [nodes path]
  (->> nodes
       (filter (fn [[_ a]] (and (= "anchor" (:type a)) (= path (get-in a [:semantics :path])))))
       (map key)
       sort
       vec))

(defn- candidates
  "`{:ordered [id …] :rows rows? :not-in-force left?}`: the node ids a valid `spec` chooses in
   graph `g` of `db`, in truncation order. `opts` carries `:query-fn` (Datalog over `db`)
   and, for a spec with `:standing true`, `:standing-fn` (the session's standing selection of
   `db`, as `{:query-fn :left-out}`); the query then runs over only what stands and
   `:not-in-force` says what was left out."
  [hidx db g spec {:keys [query-fn standing-fn]}]
  (let [nodes (:nodes g)
        rels (vec (:relations spec))
        tys (vec (:types spec))
        node-ok? (fn [id] (types-match? hidx tys (get nodes id)))
        ids-of (fn [rows]
                 (->> (scalars rows)
                      (filter #(and (string? %) (contains? nodes %)))
                      (filter node-ok?)
                      distinct sort vec))]
    (cond
      (contains? spec :focus)
      (let [r (ref/parse (:focus spec))
            focus (ref/render r)
            seeds (if (= :doc (:kind r))
                    (anchored-in nodes (:path r))
                    (do (when-not (contains? nodes focus)
                          (err/raise :ref/unknown (str "reference " (pr-str focus) " is not a node of the graph")
                                     {:ref focus}))
                        [focus]))
            dist (walk g seeds (or (:depth spec) 1) (keyword (name (or (:direction spec) :both)))
                       #(relation-matches? hidx rels %) node-ok?)]
        {:ordered (mapv key (sort-by (juxt val key) dist)) :dist dist :seeds seeds})

      (contains? spec :query)
      (let [standing? (boolean (:standing spec))]
        (when (and standing? (not standing-fn))
          (err/raise :view/invalid
                     (str "invalid view spec: :standing true needs the standing selection of the session "
                          "(the caller gave no :standing-fn)")
                     {:spec spec}))
        (if-not standing?
          (let [rows (query-fn (read-query spec))]
            {:ordered (ids-of rows) :rows (json-rows rows)})
          (let [q (read-query spec)
                ;; as `q` with :standing: the answer over the whole db says which nodes the
                ;; view looked at; the left-out statements are the ones that name them
                ;; (a term is named "t" in the graph and "term:t" in the query rows)
                shown (into #{} (filter string?) (scalars (query-fn q)))
                ends (fn [p] (mapcat (fn [e]
                                       (if (and (map? e) (contains? e :term))
                                         [(ref/node-id e) (str "term:" (:term e))]
                                         [(ref/node-id e)]))
                                     [(:a p) (:b p)]))
                {ask :query-fn left-out :left-out} (standing-fn db nil)
                rows (ask q)
                names? (fn [p] (boolean (some #(contains? shown %) (ends p))))]
            {:ordered (ids-of rows) :rows (json-rows rows) :not-in-force (left-out names?)})))

      :else
      (let [prefix (:hierarchy spec)]
        {:ordered (->> nodes
                       (filter (fn [[_ a]] (and (= "term" (:type a))
                                                (hierarchy/descends? hidx prefix false (get-in a [:semantics :term])))))
                       (map key)
                       (filter node-ok?)
                       sort vec)}))))

(defn- traversal-edge?
  "True when edge `e` joins nodes at consecutive distances in `dist`."
  [dist e]
  (= 1 (abs (- (get dist (:from e)) (get dist (:to e))))))

(defn- looked
  "What a view looked at (docs/v2/principios.md, principle 8): `{:mode
   \"focus\"|\"query\"|\"hierarchy\" :limit :truncated}`, plus around a focus
   `:depth`, `:direction` (a string) and `:hidden-edges`. For a `doc:` focus
   that answers no nodes, `:empty-reason` says why when `exists?` (a
   function of a project path) can tell: `\"sin-marcado\"` (the file is
   there and nothing anchors in it) or `\"archivo-inexistente\"`."
  [spec {:keys [limit truncated hidden-edges nodes]} exists?]
  (let [mode (cond (contains? spec :focus) "focus" (contains? spec :query) "query" :else "hierarchy")
        r (when (= "focus" mode) (ref/parse (:focus spec)))
        empty-reason (when (and (= :doc (:kind r)) (empty? nodes) exists?)
                       (if (exists? (:path r)) "sin-marcado" "archivo-inexistente"))]
    (cond-> {:mode mode :limit limit :truncated truncated}
      (= "focus" mode) (assoc :depth (or (:depth spec) 1)
                              :direction (name (or (:direction spec) :both))
                              :hidden-edges hidden-edges)
      empty-reason (assoc :empty-reason empty-reason))))

(defn view-data
  "The subgraph a view chooses over `db`: `x` is a spec map, a declared view
   name or `{:view name}`. Returns `{:spec :nodes [{:id :kind :label :types
   :parent :origin}] :edges [{:id :source :target :relation
   :relation-ancestors :context}] :groups [{:id :label :parent :how}] :truncated
   bool}` (nodes also carry `:parent-how`, edges `:how`, `:by` and, with
   ancestors, `:ancestors-how`, groups `:how`), plus `:view` for a declared view, `:rows`
   for a query and, for a `:standing true` query, `:not-in-force` (how many statements were
   left out and why), and, around a focus, `:hidden-edges` (how many edges between kept nodes `:edges \"tree\"`
   left out) and `:focus-nodes`, the kept nodes at distance 0 (the focus, or
   the anchors of a `doc:` focus). Raises
   `:view/invalid` on an invalid spec, `:view/unknown` on an undeclared view
   and `:ref/unknown` when the focus is not a node of the graph (a `doc:`
   focus is never unknown: a document without marking answers no nodes). `opts` may
   carry `:default-edges` (`\"tree\"` or `\"all\"`), the edge choice used
   around a focus when the spec does not set `:edges`: the graph explorer keeps
   `\"tree\"`, while drawing a notation asks for `\"all\"` because a diagram
   must not lose relations between nodes at the same distance. `opts` may
   also carry `:exists?`, a function of a project path that tells whether
   the file is there. `:query-fn` (`[query & inputs]`, over `db`) answers the
   Datalog of a `:query` spec. A `:query` spec with `:standing true` runs that
   Datalog over only what stands instead — through `:standing-fn`
   (`(fn [db as-of])`, the session's standing selection, answering `{:query-fn
   :left-out}`) — and the answer carries `:not-in-force`: how many statements were
   left out and why, of those that name the nodes shown. It does not annotate
   certainty: the operation that answers a view (`kimun.source-reading.sdk`,
   `view-data`) adds `:certainty` to the nodes and to `:looked` (principle 7).

   A node is labelled by its declared title (`declared-titles`) when it has
   one, and an edge whose proposition has one carries it as `:notes`. The
   metadata of the answer names, under `::title-edges`, the `[source relation
   id]` of the shown edges that only say again such a title.

   Every answer says what it looked at in `:looked` (`looked`): the mode,
   the limit and whether it truncated; around a focus the depth, the
   direction and the hidden edges; for a `doc:` focus without nodes, with
   `:exists?`, the `:empty-reason`."
  ([db x] (view-data db x {}))
  ([db x {:keys [default-edges exists? query-fn standing-fn] :or {default-edges "tree"}}]
  (let [view-name (cond (string? x) x
                        (and (map? x) (contains? x :view)) (str (:view x)))
        spec (db/check-view-spec (if view-name (:spec (lookup db view-name)) x))
        hidx (hierarchy/db-index db)
        g (m/db->graph db)
        titles (titles-of g (support/replaced-ids (:propositions db)))
        declared-types (titles-of g (support/replaced-ids (:propositions db)) type-relations)
        locals (local-ids-of g (support/replaced-ids (:propositions db)))
        {:keys [ordered rows dist seeds not-in-force]} (candidates hidx db g spec {:query-fn query-fn
                                                                                   :standing-fn standing-fn})
        limit (or (:limit spec) default-limit)
        kept-ids (vec (take limit ordered))
        kept (set kept-ids)
        placed (into {} (map (fn [id] [id (place kept (parent-name hidx (get-in g [:nodes id])))])) kept-ids)
        rels (vec (:relations spec))
        between (filter #(and (contains? kept (:from %)) (contains? kept (:to %))
                              (relation-matches? hidx rels (:type %)))
                        (:edges g))
        tree? (and dist (not= "all" (or (:edges spec) default-edges)))
        shown (if tree? (filter #(traversal-edge? dist %) between) between)
        hidden (when dist (- (count between) (count shown)))]
    (cond-> {:spec spec
             :looked (looked spec {:limit limit :truncated (> (count ordered) limit)
                                   :hidden-edges hidden :nodes kept-ids}
                             exists?)
             :nodes (vec (for [id (sort kept-ids)]
                           (node-entry hidx id (get-in g [:nodes id]) (first (get placed id)) (get titles id) (get declared-types id) (get locals id))))
             :edges (->> shown
                         (map #(edge-entry hidx titles %))
                         (sort-by (juxt :id :source :target))
                         vec)
             :groups (groups-for hidx kept (keep second (vals placed)))
             :truncated (> (count ordered) limit)}
      view-name (assoc :view view-name)
      not-in-force (assoc :not-in-force not-in-force)
      true (with-meta {::title-edges (title-edges g titles shown)})
      dist (assoc :hidden-edges hidden
                  :focus-nodes (filterv kept seeds))
      (contains? spec :query) (assoc :rows rows)))))

(defn project-view
  "Projects `x` over `db` under the uniform Ring 3 envelope
   `{:data :projection :lost :looked :empty-reason}` without altering
   the legacy shape returned by `view-data`."
  ([db x] (project-view db x {}))
  ([db x opts]
   (let [vd (view-data db x opts)
         lost (cond-> []
                (pos? (or (:hidden-edges vd) 0))
                (conj {:what :hidden-edges :count (:hidden-edges vd)})
                (:truncated vd)
                (conj {:what :truncated :limit (get-in vd [:looked :limit])}))
         empty-r (or (get-in vd [:looked :empty-reason])
                     (when (empty? (:nodes vd)) "sin-nodos"))]
     {:data vd
      :projection {:id 'kimun/views
                   :rules "view-data selection over canonical Kernel DB (focus/query/hierarchy, limit, edge mode)"
                   :conserves :part
                   :check :roundtrip
                   :lost lost}
      :lost lost
      :looked (:looked vd)
      :empty-reason empty-r})))

(def projection-descriptor
  "Ring 3 executable projection descriptor for `kimun.views.views`."
  {:id 'kimun/views
   :requires-ontologies []
   :rules "view-data selection over canonical Kernel DB"
   :keeps [:nodes :edges :groups :looked]
   :project (fn [db opts]
              (project-view db (or (:spec opts) {:hierarchy "UI"}) (dissoc (or opts {}) :spec)))
   :read-back (fn [_db out _opts]
                {:nodes (set (map :id (get-in out [:data :nodes])))
                 :edges (set (map (juxt :source :relation :target) (get-in out [:data :edges])))})
   :check-roundtrip (fn [db out opts]
                      (let [re (project-view db (or (:spec opts) {:hierarchy "UI"}) (dissoc (or opts {}) :spec))]
                        {:ok (= out re)
                         :lost (:lost out)}))})
