(ns kimun.face.cli.main
  "Entry point of the `kimun` CLI (docs/v2/06 §1): parses the command
   line, routes the first token to a command group, renders one envelope on
   stdout and exits with its code. `run` is the pure-of-process core used by
   tests; `-main` adds printing and `System/exit`."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.face.cli.args :as args]
            [kimun.face.cli.commands.code :as code]
            [kimun.face.cli.commands.declare :as declare]
            [kimun.face.cli.commands.direct :as direct]
            [kimun.face.cli.commands.fields :as fields]
            [kimun.face.cli.commands.include :as include]
            [kimun.face.cli.commands.mcp :as mcp]
            [kimun.face.cli.commands.pkg :as pkg]
            [kimun.face.cli.commands.serve :as serve]
            [kimun.face.cli.commands.sparql :as sparql]
            [kimun.face.cli.commands.stores :as stores]
            [kimun.face.cli.commands.vocab :as vocab]
            [kimun.face.cli.errors :as errors]
            [kimun.face.cli.out :as out]
            [kimun.face.cli.repl :as repl]
            [kimun.ops.plugins :as core-plugins]))

(declare run version-data)

(def groups
  "First token → group dispatch `(fn [subcommand args opts ctx] envelope)`,
   where `args` are the positional tokens after the subcommand."
  {"eval" (fn [sub args opts ctx]
            (core-plugins/eval-command (if (some? sub) (vec (cons sub args)) (vec args)) opts ctx))
   "repl" repl/dispatch
   "plugins" core-plugins/plugins-dispatch
   "types" core-plugins/types-dispatch
   "view" core-plugins/view-dispatch
   "stores" stores/dispatch
   "declare" declare/dispatch
   "fields" fields/dispatch
   "sparql" sparql/dispatch
   "vocab" vocab/dispatch
   ;; `run` is injected: the HTTP surface cannot require this namespace
   "serve" (fn [sub args opts ctx] (serve/dispatch sub args opts (assoc ctx :run run)))
   "code" code/dispatch
   ;; `run` and the version are injected: the command cannot require this namespace
   "mcp" (fn [sub args opts ctx] (mcp/dispatch run (:version (version-data)) sub args opts ctx))
   "pkg" pkg/dispatch
   "include" include/dispatch
   "extract" (direct/dispatcher "extract")
   "render" (direct/dispatcher "render")
   "validate" (direct/dispatcher "validate")})

(def group-specs
  "The option spec of every group, merged: a group declares its own options
   in its `spec` var, so adding a group never edits `kimun.face.cli.args`. Two
   groups may share an option name only with the same meaning."
  (merge stores/spec serve/spec code/spec mcp/spec pkg/spec sparql/spec include/spec direct/spec vocab/spec fields/spec declare/spec core-plugins/spec repl/spec))

(def usage
  "Usage text shown by `kimun`, `kimun help` and `--help`."
  (str/join "\n"
            ["kimun — content-addressed knowledge store (SLDB v2)"
             ""
             "usage: kimun <group> <command> [options]"
             "       kimun '<s-expr>' | eval '<s-expr>' | repl"
             "       kimun --version | --help"
             ""
             "kernel & plugins:"
             "  '(...)' | eval [EXPR | -f FILE | --stdin] [--datalevin|--memory|--engine ENGINE] [--read-only] [--no-reading] [--tolerant]  evaluate Clojure / Datalog / SDK S-expressions over kernel DB"
             "  repl [--datalevin|--memory|--engine ENGINE]   stateful interactive Clojure S-expression REPL on stdin/stdout"
             "  plugins [list | show NAME]    list or inspect active baseline and project-governed plugins (`kimun/plugins/*.clj`)"
             "  types list | check [FILE…] | compact [PATH…] [--cluster] [--min-run N]  universal typing & AST compaction"
             "  pkg check [--ring N] | list [--ring N] | new --ring <1|2|3|4> <id> [--dir DIR] [--prefix P] [--iri I] [--quarantine --retire-when C] [--overwrite]   validate pkg.edn manifests, list in ring order, or scaffold per-ring package"
             "  sparql QUERY | -f|--file FILE [--context C] [--limit N]   read-only SPARQL query (SELECT/ASK/CONSTRUCT/DESCRIBE) over TriG projection"
             "  vocab check [PREFIX] | compile FILE --prefix P [--iri I] [--out F] [--author N] [--url U] [--rdf-format turtle|xml]   check the compiled vocabularies (source sha, round-trip) or compile Turtle/RDF-XML into a vocab.<P> context"
             "  view export --view NAME|EDN --notation ID [--out FILE]   specIR spec YAML of a view (statechart, uml-class, component, activity); FILE stays under the project root"
             ""
             "groups:"
             "  stores health [--full]      verdict: ok | degraded (run: …) | needs-human (inspect: …); opens only what git says changed since the pointer"
             "  stores sense [--once] [--full]   one read-only observation: structured signals; opens only what git says changed since the pointer (--full: every document)"
             "  stores changed [--since COMMIT]   what git says changed since COMMIT (default: the pointer) and the state of the marks in those files; read-only"
             "  stores seen [--set COMMIT]   the pointer \"looked up to this commit\" (seen.edn): read it, or move it (COMMIT; HEAD is one); writes only seen.edn"
             "  stores heartbeat [--interval SECONDS] [--beats N] [--full]   repeat that observation; NDJSON stream on stdout, writes nothing"
             "  include check [--staged] · gitignore [--write] · hook --install|--uninstall"
             "                              what this repo versions in git, from kimun.include.edn"
             "  extract [MODEL] --input DOC.md [-o|--output FILE]   typed payload of a document (no store needed)"
             "  render [MODEL] --data PAYLOAD.json|yaml [-o|--output FILE]   Markdown of a payload"
             "  validate [MODEL] --input DOC.md | --data FILE [--mode render-validity|strict-roundtrip]"
             "                              MODEL (or --model): X.edn | def-projection NAME in kimun/"
             "  fields get DOC PATH · fields set DOC PATH VALUE"
             "                              read or write one field of a linked projection document"
             "  declare read [FILE…] [--declared-only]   evaluate declaration files (Clojure; none: the *.clj under kimun/) as one project and show their propositions, and the ones their (reading …) readers read from the project files; --declared-only runs no reader"
             "  declare add --to FILE 'FORM' [--context NAME] [--by NAME] [--entry NAME]   append one form to a declaration file if the set still evaluates and the form is new (--context creates the file); the only write of the group"
             "  declare anchors [FILE…] [--since COMMIT]   resolve the (at …) anchors of declarations against the files; with a commit (or the pointer of a store here) git says what changed; read-only"
             "  declare terms [FILE…]       every term of the declarations with how many propositions name it and its dotted ancestors (implicit ones marked); read-only"
             "  declare about TERM [FILE…] [--exact] · about --path PATH [FILE…] · about --proposition ID [FILE…]   the propositions where TERM (or a more specific one) appears; or what is known of a project file (anchors on it, (files …) patterns that reach it); read-only"
             "  declare members 'PATTERN'   the project files (from the project root) (git's, else the directory's) a (files PATTERN) node reaches, expanded now; read-only"
             "  declare generate [--check]  run the recipes of (generated PATH RECIPE) and write each generated document (atomic; never under kimun/, .git/ or .kimun/; if a recipe fails, none); --check writes nothing and exits 3 if any differs"
             "  declare preview [PATH…]     preview the text of (generated PATH RECIPE) in memory without writing; optional PATH filters to those declared recipes"
             "  code catalog                list the read-only Clojure SDK (`sdk/*`) for Code Mode"
             "  code eval CODE              evaluate a read-only Clojure expression in an isolated SCI subprocess (`sdk/*`, 5000 ms timeout, 64 KiB cap; pass `--` before expressions starting with `-`)"
             "  serve [--port N] [--host H] [--token T] [--cors]   HTTP API over the commands (default 127.0.0.1:8787; a non-loopback --host or --cors needs a token; routes are confined to the project)"
             "                              --token (or $KIMUN_SERVE_TOKEN) requires `Authorization: Bearer TOKEN`"
             "  mcp                         MCP server over stdio (JSON-RPC, one message per line): declare, stores, code, eval, plugins and types commands as tools (docs/v2/06, section mcp)"
             ""
             "options:"
             "  --store PATH    store directory (.kimun or its project dir); else $KIMUN_STORE, else walk-up"
             "  --format FMT    json (default) | edn | text | md | yaml | ast"
             "  --actor NAME    actor recorded in transactions (default human/$USER)"
             "  --debug         print the stacktrace of an unexpected error to stderr"
             "  --wait          if another process is writing the store, wait for it (default: fail with store/busy)"
             ""
             "exit codes: 0 ok · 1 missing · 2 ambiguous · 3 rejected · 4 conflict · 5 store · 6 usage · 7 capability · 70 unexpected"]))

(defn- resource-text [name]
  (some-> (io/resource name) slurp str/trim))

(defn version-data
  "`{:version :kernel :bb :git}` from resources/VERSION, the running Babashka
   and resources/git-sha (\"dev\" when absent)."
  []
  {:version (or (resource-text "VERSION") "unknown")
   :kernel "sldb-v2"
   :bb (or (System/getProperty "babashka.version") "n/a")
   :git (or (resource-text "git-sha") "dev")})

(defn- format-of
  "The `--format` value present in raw `argv`, for rendering parse errors."
  [argv]
  (let [v (second (drop-while #(not= "--format" %) argv))]
    (if (contains? args/formats v) v "json")))

(defn- route [{:keys [args opts]} ctx argv]
  (let [[group sub] args]
    (cond
      (or (empty? argv) (:help opts) (= "help" group))
      (out/ok "help" {:data {:usage usage}})

      (or (:version opts) (= "version" group))
      (out/ok "version" {:data (version-data)})

      (contains? groups group)
      ((groups group) sub (vec (drop 2 args)) opts ctx)

      (and (string? group) (str/starts-with? (str/triml group) "("))
      (core-plugins/eval-command (vec args) opts ctx)

      :else
      (or (core-plugins/dispatch-governed group sub (vec (drop 2 args)) opts ctx)
          (out/failure :eval/not-available
                       (str "the evaluator surface (kimun " (str/join " " args) ") is not a known group or governed plugin; known groups: " (str/join ", " (sort (keys groups))))
                       {:tokens (vec args)}
                       6)))))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting. Every error becomes a
   failure envelope through `kimun.face.cli.errors/wrap`."
  [argv env cwd]
  (let [argv (vec argv)
        parsed (errors/wrap #(args/parse argv env group-specs))]
    (if (false? (:ok parsed))
      {:envelope parsed :fmt (format-of argv)}
      (let [ctx {:env env :cwd cwd}
            envelope (errors/wrap #(route parsed ctx argv))
            help? (= "help" (:command envelope))]
        {:envelope envelope
         :fmt (if help? "text" (get-in parsed [:opts :format]))
         :debug (boolean (get-in parsed [:opts :debug]))}))))

(defn -main
  "Prints the envelope of `run` to stdout and exits with its code; with
   `--debug` the stacktrace of a failure goes to stderr. An envelope whose
   metadata says `:streamed` already wrote its output and is not printed."
  [& argv]
  (let [{:keys [envelope fmt debug]} (run argv (System/getenv) (System/getProperty "user.dir"))]
    (when-not (:streamed (meta envelope))
      (println (out/emit envelope fmt)))
    (when-let [t (and debug (:throwable (meta envelope)))]
      (binding [*out* *err*] (.printStackTrace ^Throwable t (java.io.PrintWriter. *out* true))))
    (flush)
    (System/exit (out/exit-code envelope))))
