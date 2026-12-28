(ns kimun.command.commands.graph
  "The `kimun graph` command group over the project's propositions: `data` (the node/link graph
   `GET /api/graph` serves, `{:nodes :edges :stats}`), `cycles`, `node`, `edges-from`,
   `edges-to`, `neighbors`, `descendants`, `parent`, `roots`, `path`, `order`, `components`,
   `similar`, `find` and `export` (the portable node-link, which `-o` writes inside the project).
   Read-only except `export -o`; all take the same live session `eval` takes (`--memory`,
   `--no-reading`)."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.envelope.interface :as env]
            [kimun.graph-analysis.interface.traversal :as traversal]
            [kimun.project-session.interface :as project-session]
            [kimun.project-files.interface.project-files :as project-files]))

(defn- positive-int
  "`raw` as a positive integer, or `cli/usage` naming `flag`."
  [flag raw]
  (let [n (cond
            (nil? raw) nil
            (integer? raw) (long raw)
            (string? raw) (try (Long/parseLong (str/trim raw)) (catch Exception _ nil)))]
    (when (some? raw)
      (when-not (and n (pos? n))
        (cli-args/usage! "graph" (str "invalid " flag " " (pr-str raw) "; expected a positive integer")
                         {:option flag :value raw})))
    n))

(defn- opts->
  "The SDK options of `--relation`, `--kind` and `--limit`, dropping the absent ones."
  [opts]
  (let [limit (positive-int "--limit" (:limit opts))
        relation (let [r (:relation opts)] (when (string? r) (let [t (str/trim r)] (when (seq t) t))))
        kind (let [k (:kind opts)] (when (string? k) (let [t (str/trim k)] (when (seq t) t))))]
    (cond-> {}
      relation (assoc :relation relation)
      kind (assoc :kind kind)
      limit (assoc :limit limit))))

(defn- checked
  "The SDK options `o` with `:relation` in full, once it and the node `ids` are
   known to the graph (`graph/missing`, `graph/unknown-relation`, `graph/ambiguous`)."
  [o opts cwd ids]
  (if (or (:relation o) (seq ids))
    (let [rel (traversal/resolve-names (:sdk opts) cwd {:nodes ids :relation (:relation o)})]
      (cond-> o rel (assoc :relation rel)))
    o))

(defn- no-args!
  "`cli/usage` when `sub` got positional arguments it does not take."
  [sub args]
  (when (seq args)
    (cli-args/usage! "graph" sub (str "`graph " sub "` takes no positional arguments")
                     {:args (vec args)})))

(defn- single-arg!
  "The only positional argument of `sub`, trimmed, or `cli/usage`: it needs one and takes just
   one (an extra one is a mistake, not something to ignore)."
  [sub args what]
  (let [arg (first args)]
    (when (next args)
      (cli-args/usage! "graph" sub (str "`graph " sub "` takes exactly one " what)
                       {:args (vec args)}))
    (when-not (and (string? arg) (not (str/blank? (str/trim arg))))
      (cli-args/usage! "graph" sub (str "`graph " sub "` needs " what) {:args (vec args)}))
    (str/trim arg)))

(defn data-cmd
  "`graph data [--relation R] [--kind K] [--limit N]`: the propositions as a
   node/link graph, the same `(graph-data …)` `GET /api/graph` returns."
  [args opts {:keys [cwd]}]
  (no-args! "data" args)
  (let [o (checked (opts-> opts) opts cwd [])
        sexpr (if (seq o) (list 'graph-data o) '(graph-data))
        [g] (project-session/eval-ro (:sdk opts) cwd sexpr)
        nodes (:nodes g)
        edges (:edges g)]
    (env/ok "graph data"
            {:data {:nodes nodes
                    :edges edges
                    :stats (or (:stats g) {:nodes (count nodes) :edges (count edges)})
                    :options o}})))

(defn cycles-cmd
  "`graph cycles [--relation R] [--limit N]`: the relations a declaration closes
   into a cycle, with the paths, as `(graph-cycles …)`."
  [args opts {:keys [cwd]}]
  (no-args! "cycles" args)
  (let [o (checked (dissoc (opts-> opts) :kind) opts cwd [])
        sexpr (if (seq o) (list 'graph-cycles o) '(graph-cycles))
        [c] (project-session/eval-ro (:sdk opts) cwd sexpr)]
    (env/ok "graph cycles" {:data c})))

(defn- node-id
  "The ID argument of a traversal subcommand, or `cli/usage`."
  [sub args]
  (single-arg! sub args "node ID"))

(defn- relation!
  "`--relation`, or `cli/usage` for `sub`, which needs it to `why`."
  [sub opts args why]
  (or (:relation (opts-> opts))
      (cli-args/usage! "graph" sub (str "`graph " sub "` needs --relation R: " why) {:args (vec args)})))

(defn edges-from-cmd
  "`graph edges-from NODE`: the propositions whose subject is NODE, as
   `sldb.api.graph.edges_from` lists them, each with its object and relation."
  [args opts {:keys [cwd]}]
  (let [id (node-id "edges-from" args)]
    (env/ok "graph edges-from" {:data (traversal/edges-from (:sdk opts) cwd id)})))

(defn edges-to-cmd
  "`graph edges-to NODE`: the propositions whose object is NODE, each with its
   subject and relation."
  [args opts {:keys [cwd]}]
  (let [id (node-id "edges-to" args)]
    (env/ok "graph edges-to" {:data (traversal/edges-to (:sdk opts) cwd id)})))

(defn node-cmd
  "`graph node ID`: the node as `graph data` shows it, with what leaves it and
   what reaches it (the `parent`/`sources`/`targets` a consumer asks of a
   snapshot), or `graph/missing` (1) when the declarations name no such node."
  [args opts {:keys [cwd]}]
  (let [id (node-id "node" args)]
    (env/ok "graph node" {:data (traversal/node-detail (:sdk opts) cwd id)})))

(defn neighbors-cmd
  "`graph neighbors NODE [--relation R]`: the nodes NODE is joined to by any
   relation (or by that one), each with the relation that joins it."
  [args opts {:keys [cwd]}]
  (let [id (node-id "neighbors" args)
        rel (:relation (opts-> opts))]
    (env/ok "graph neighbors" {:data (traversal/neighbors (:sdk opts) cwd id rel)})))

(defn descendants-cmd
  "`graph descendants NODE --relation R`: the transitive closure of NODE over
   relation R, nearest first, as `descendants`/`children` a consumer asks of a
   snapshot; a cycle is walked once and never loops."
  [args opts {:keys [cwd]}]
  (let [id (node-id "descendants" args)
        rel (relation! "descendants" opts args "the relation to walk")]
    (env/ok "graph descendants" {:data (traversal/descendants (:sdk opts) cwd id rel)})))

(defn parent-cmd
  "`graph parent NODE --relation R`: the nodes that reach NODE in one step over R
   (`descendants` walked backwards), nearest first; a node nobody reaches over R has none."
  [args opts {:keys [cwd]}]
  (let [id (node-id "parent" args)
        rel (relation! "parent" opts args "the relation to walk")]
    (env/ok "graph parent" {:data (traversal/parents (:sdk opts) cwd id rel)})))

(defn roots-cmd
  "`graph roots --relation R`: the tops of relation R, the nodes that reach another node
   over R and that no other node reaches over R (so a node outside R is not a root of it,
   and a cycle with no entrance has no root). Ordered by node."
  [args opts {:keys [cwd]}]
  (let [_ (no-args! "roots" args)
        rel (relation! "roots" opts [] "the relation whose tops are asked for")]
    (env/ok "graph roots" {:data (traversal/roots (:sdk opts) cwd rel)})))

(defn- rdf-export
  "`graph export --rdf trig|turtle [--context C] [-o FILE]`: the project as an RDF document,
   the SDK `(export-rdf {:format :contexts})`. Without `-o` the answer is the document, a
   string that `--format text` prints alone; with it, where it was written under the root."
  [opts cwd]
  (let [syntax (str/lower-case (str/trim (str (:rdf opts))))
        _ (when-not (#{"trig" "turtle"} syntax)
            (cli-args/usage! "graph" "export" (str "`graph export --rdf` takes trig or turtle, got " (pr-str (:rdf opts))) {:rdf (:rdf opts)}))
        contexts (some->> (:context opts) str (#(str/split % #",")) (map str/trim) (remove str/blank?) vec)
        [value] (project-session/eval-ro (:sdk opts) cwd (list 'export-rdf (cond-> {:format (keyword syntax)} (seq contexts) (assoc :contexts contexts))))
        out-file (or (:output opts) (:out opts))]
    (cond
      (nil? out-file) (env/ok "graph export" {:data (:text value)})
      (str/blank? (str out-file)) (cli-args/usage! "graph" "export" "`graph export -o FILE` needs a path, not an empty one" {})
      :else (env/ok "graph export"
                    {:data (cond-> (array-map :path (project-files/write-project-file! cwd (str/trim out-file) (:text value))
                                              :format (:format value))
                             (seq contexts) (assoc :contexts contexts)
                             true (assoc :triples (:triples value) :lost (count (:lost value)) :lines-counted (:lines-counted value)))}))))

(defn export-cmd
  "`graph export [-o FILE] [--relation R]`: the whole graph as the portable node-link map
   (`{\"directed\" \"multigraph\" \"graph\" \"nodes\" \"links\"}`), the shape a graph UI
   consumes; `-o FILE` writes it under the project root instead of answering with it.
   `--rdf trig|turtle [--context C]` exports it as an RDF document instead (`rdf-export`)."
  [args opts {:keys [cwd]}]
  (no-args! "export" args)
  (if (contains? opts :rdf)
    (rdf-export opts cwd)
    (let [o (checked (dissoc (opts-> opts) :kind :limit) opts cwd [])
          [nl] (project-session/eval-ro (:sdk opts) cwd (if (seq o) (list 'graph-node-link o) '(graph-node-link)))
          out-file (or (:output opts) (:out opts))
          _ (when (and (some? out-file) (str/blank? (str out-file)))
              (cli-args/usage! "graph" "export" "`graph export -o FILE` needs a path, not an empty one" {}))]
      (if (some? out-file)
        ;; the written file stays inside the project, as every file this CLI writes: `..`, an
        ;; absolute path or `.git`/`.kimun` are `path/forbidden`, not a place to write (2026-12-14).
        (let [rel (project-files/write-project-file! cwd (str/trim out-file) (json/generate-string nl))]
          (env/ok "graph export"
                  {:data {:path rel
                          :nodes (count (get nl "nodes"))
                          :links (count (get nl "links"))}}))
        (env/ok "graph export"
                {:data {:nodes (get nl "nodes")
                        :links (get nl "links")
                        :graph (dissoc nl "nodes" "links")}})))))

(defn find-cmd
  "`graph find TEXT [--kind K] [--limit N]`: the nodes whose ID or label holds TEXT, case
   insensitive, best match first (exact label, label prefix, exact ID, then the ones that
   hold it). It is text over the graph, not over the files: what the declarations name."
  [args opts {:keys [cwd]}]
  (let [query (single-arg! "find" args "text to look for")
        kind (:kind (opts-> opts))
        limit (or (:limit (opts-> opts)) 20)
        found (traversal/find-nodes (:sdk opts) cwd query kind limit)]
    (env/ok "graph find"
            {:data {:query query
                    :kind kind
                    :count (count found)
                    :nodes found}})))

(defn path-cmd
  "`graph path FROM TO [--relation R] [--directed]`: shortest path between two
   node ids as `{:from :to :path [ids] :length n}`; `:path` nil when there is none."
  [args opts {:keys [cwd]}]
  (when-not (= 2 (count args))
    (cli-args/usage! "graph" "path" "`graph path` takes FROM and TO, exactly two node ids"
                     {:args (vec args)}))
  (let [[from to] (mapv #(str/trim (str %)) args)
        _ (when (or (str/blank? from) (str/blank? to))
            (cli-args/usage! "graph" "path" "`graph path` needs two non-blank node ids" {:args (vec args)}))
        o (cond-> (checked (dissoc (opts-> opts) :kind :limit) opts cwd [from to])
            (:directed opts) (assoc :directed true))
        form (if (seq o) (list 'graph-path from to o) (list 'graph-path from to))
        [path] (project-session/eval-ro (:sdk opts) cwd form)]
    (env/ok "graph path"
            {:data {:from from :to to :path path
                    :length (when path (dec (count path)))}})))

(defn order-cmd
  "`graph order [--relation R]`: dependency layers of the graph
   (`{:layers [[id ...] ...] :order [id ...]}`); a cycle is `graph/cycle` (3)."
  [args opts {:keys [cwd]}]
  (no-args! "order" args)
  (let [o (checked (dissoc (opts-> opts) :kind :limit) opts cwd [])
        form (if (seq o) (list 'graph-order o) '(graph-order))
        [layers] (project-session/eval-ro (:sdk opts) cwd form)]
    (env/ok "graph order"
            {:data {:layers layers :order (vec (mapcat identity layers))}})))

(defn components-cmd
  "`graph components [--relation R]`: weakly connected components and isolated
   nodes as `{:components [[id ...] ...] :isolated [id ...]}`."
  [args opts {:keys [cwd]}]
  (no-args! "components" args)
  (let [o (checked (dissoc (opts-> opts) :kind :limit) opts cwd [])
        form (if (seq o) (list 'graph-components o) '(graph-components))
        [res] (project-session/eval-ro (:sdk opts) cwd form)]
    (env/ok "graph components" {:data res})))

(defn similar-cmd
  "`graph similar ID [--relation R] [--limit N]`: nodes that share targets with
   ID along the walked relations, as `{:node id :similar [{:id :shared}]}`."
  [args opts {:keys [cwd]}]
  (let [id (single-arg! "similar" args "node ID")
        o (checked (dissoc (opts-> opts) :kind) opts cwd [id])
        form (if (seq o) (list 'graph-similar id o) (list 'graph-similar id))
        [pairs] (project-session/eval-ro (:sdk opts) cwd form)]
    (env/ok "graph similar"
            {:data {:node id
                    :similar (mapv (fn [[i n]] {:id i :shared n}) pairs)}})))

(def spec
  "Option of the `graph` command group that no other group owns; `--kind` and
   `--limit` are the shared options of `kimun.surface.specs`."
  {:relation {:ref "R" :desc "Only this relation, as its context writes it (graph data, graph cycles)"}
   :directed  {:desc "Follow the graph directed (graph path)" :coerce :boolean}
   :rdf       {:ref "SYNTAX" :desc "graph export: the project as an RDF document, trig or turtle, instead of the node-link map (--context C keeps those contexts)"}})

(def commands
  "Subcommand name -> command fn `(fn [args opts ctx] envelope)`."
  {"data" data-cmd
   "cycles" cycles-cmd
   "edges-from" edges-from-cmd
   "edges-to" edges-to-cmd
   "node" node-cmd
   "neighbors" neighbors-cmd
   "descendants" descendants-cmd
   "find" find-cmd
   "export" export-cmd
   "parent" parent-cmd
   "roots" roots-cmd
   "path" path-cmd
   "order" order-cmd
   "components" components-cmd
   "similar" similar-cmd})

(defn dispatch
  "Runs subcommand `sub` of the `graph` group; missing or unknown is `cli/usage`."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (env/failure :cli/usage
                 (str (if sub (str "unknown subcommand `graph " sub "`") "missing subcommand for `graph`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "graph" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
