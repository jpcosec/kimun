(ns kimun.face.cli.commands.graph
  "The `kimun graph` command group over the project's propositions: `data`
   (the node/link graph `GET /api/graph` serves, `{:nodes :edges :stats}`) and
   `cycles` (declared relations that close a cycle). Both are read-only and
   take the same live session `eval` takes (`--memory`, `--no-reading`)."
  (:require [clojure.string :as str]
            [kimun.face.cli.args :as cli-args]
            [kimun.face.cli.out :as out]
            [kimun.ops.stores :as ops-stores]))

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

(defn data-cmd
  "`graph data [--relation R] [--kind K] [--limit N]`: the propositions as a
   node/link graph, the same `(graph-data …)` `GET /api/graph` returns."
  [_args opts {:keys [cwd]}]
  (let [o (opts-> opts)
        sexpr (if (seq o) (list 'graph-data o) '(graph-data))
        [g] (ops-stores/eval-ro cwd sexpr)
        nodes (:nodes g)
        edges (:edges g)]
    (out/ok "graph data"
            {:data {:nodes nodes
                    :edges edges
                    :stats (or (:stats g) {:nodes (count nodes) :edges (count edges)})
                    :options o}})))

(defn cycles-cmd
  "`graph cycles [--relation R] [--limit N]`: the relations a declaration closes
   into a cycle, with the paths, as `(graph-cycles …)`."
  [_args opts {:keys [cwd]}]
  (let [o (dissoc (opts-> opts) :kind)
        sexpr (if (seq o) (list 'graph-cycles o) '(graph-cycles))
        [c] (ops-stores/eval-ro cwd sexpr)]
    (out/ok "graph cycles" {:data c})))

(def spec
  "Option of the `graph` command group that no other group owns; `--kind` and
   `--limit` are the shared options of `kimun.face.cli.specs`."
  {:relation {:ref "R" :desc "Only this relation, as its context writes it (graph data, graph cycles)"}})

(def commands
  "Subcommand name -> command fn `(fn [args opts ctx] envelope)`."
  {"data" data-cmd
   "cycles" cycles-cmd})

(defn dispatch
  "Runs subcommand `sub` of `graph` (`data` or `cycles`)."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (out/failure :cli/usage
                 (str (if sub (str "unknown subcommand `graph " sub "`") "missing subcommand for `graph`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "graph" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
