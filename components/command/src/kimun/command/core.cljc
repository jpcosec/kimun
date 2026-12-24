(ns kimun.command.core
  "The commands of kimun: `run` takes argv, environment and working directory and
   returns the envelope. It knows no base: what only a base has (the SDK groups of
   its sessions, the command groups that need it) comes in the `base` argument."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.command.args :as args]
            [kimun.command.errors :as errors]
            [kimun.command.specs :as specs]
            [kimun.envelope.interface :as env]))

(defn- lazy-call
  "Resolves `sym` lazily on demand and invokes it with `args`."
  [sym & call-args]
  (apply (requiring-resolve sym) call-args))

(defn sdk-of
  "The `:sdk` function of the sessions, from `sym`, the var a base names its SDK
   with; the var is loaded on first use."
  [sym]
  (fn [ctx] ((requiring-resolve sym) ctx)))

(def groups
  "First token → group dispatch `(fn [subcommand args opts ctx] envelope)`,
   where `args` are the positional tokens after the subcommand. Command
   namespaces are loaded lazily so `--help` and single commands avoid loading
   unrelated groups. The groups that need a base (`serve`, `mcp`,
   `resident`) are not here: the calling base adds them (`run`)."
  {"eval"     (fn [sub args opts ctx]
                (lazy-call 'kimun.session-command.interface/eval-command (if (some? sub) (vec (cons sub args)) (vec args)) opts ctx))
   "repl"     (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/repl-dispatch sub args opts ctx))
   "plugins"  (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/plugins-dispatch sub args opts ctx))
   "types"    (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/types-dispatch sub args opts ctx))
   "view"     (fn [sub args opts ctx] (lazy-call 'kimun.session-command.interface/view-dispatch sub args opts ctx))
   "stores"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.stores/dispatch sub args opts ctx))
   "declare"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.declare/dispatch sub args opts ctx))
   "fields"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.fields/dispatch sub args opts ctx))
   "history"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.history/dispatch sub args opts ctx))
   "edit"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.edit/dispatch sub args opts ctx))
   "sparql"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.sparql/dispatch sub args opts ctx))
   "graph"    (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.graph/dispatch sub args opts ctx))
   "search"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.search/dispatch sub args opts ctx))
   ;; the anchored evaluator's verbs (docs/v2/drafts/diseno-evaluador-anclado.md): `sub` is the
   ;; first symbol, so it is put back in front of the rest
   "related"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/related-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "rel"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/rel-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "common"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/common-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "check"    (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/check-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "next"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.evaluate/next-cmd (vec (remove nil? (cons sub args))) opts ctx))
   "anchors"  (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "anchors") args opts ctx))
   "anchor"   (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "anchor") args opts ctx))
   "derive"   (fn [sub args opts ctx] ((lazy-call 'kimun.command.commands.evaluate/retired-cmd "derive") args opts ctx))
   "grep"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.grep/dispatch sub args opts ctx))
   "models"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.models/dispatch sub args opts ctx))
   "vocab"    (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.vocab/dispatch sub args opts ctx))
   "code"     (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.code/dispatch sub args opts ctx))
   "pkg"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pkg/dispatch sub args opts ctx))
   "pod"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pod/dispatch sub args opts ctx))
   "pdf"      (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.pdf/dispatch sub args opts ctx))
   "include"  (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.include/dispatch sub args opts ctx))
   "doctor"   (fn [sub args opts ctx] (lazy-call 'kimun.command.commands.doctor/dispatch sub args opts ctx))
   "extract"  (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "extract") sub args opts ctx))
   "render"   (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "render") sub args opts ctx))
   "validate" (fn [sub args opts ctx] (((requiring-resolve 'kimun.command.commands.direct/dispatcher) "validate") sub args opts ctx))})

(def group-specs
  "The option spec of every group, defined in `kimun.command.specs` so option
   parsing never requires loading all command namespaces."
  specs/group-specs)

(def usage
  "Usage text shown by `kimun`, `kimun help` and `--help`."
  (str/join "\n"
            ["kimun — content-addressed knowledge store (SLDB v2)"
             ""
             "usage: kimun <group> <command> [options]"
             "       kimun '<s-expr>' | eval '<s-expr>' | repl"
             "       kimun --version | --help"
             "       options anywhere: --format json|edn|text [--debug] · -o/--output FILE (write the result instead of printing) · -f/--file FILE (read the input/query from a file)"
             ""
             "kernel & plugins:"
             "  '(...)' | eval [EXPR | -f FILE | --stdin] [--datalevin|--memory|--engine ENGINE] [--read-only] [--no-reading] [--tolerant]  evaluate Clojure / Datalog / SDK S-expressions over kernel DB"
             "  repl [--datalevin|--memory|--engine ENGINE]   stateful interactive Clojure S-expression REPL on stdin/stdout"
             "  plugins [list | show NAME]    list or inspect active baseline and project-governed plugins (`kimun/plugins/*.clj`)"
             "  types list | check [FILE…] | compact [PATH…] [--cluster] [--min-run N]  universal typing & AST compaction"
             "  pkg check [--ring N] | list [--ring N] | new --ring <1|2|3|4> <id> [--dir DIR] [--prefix P] [--iri I] [--quarantine --retire-when C] [--overwrite]   validate pkg.edn manifests, list in ring order, or scaffold per-ring package"
             "             init --kind clj|ui [--dir DIR] [--no-lean] [--lean] · pkg init --overwrite --quarantine --retire-when CRITERIA   refuse to overwrite, run the Lean proofs, mark generated, or set the retirement condition"
             "  pkg init <name> [--kind clj|ui] [--dir DIR] [--no-lean]   generate a complete governed plugin repository (packages/, kimun.lock.edn, formal/lean, CI, hook, AGENTS.md)"
             "  doctor [--strict] [--only expected|repairable|error]   unified project diagnostics classifying findings into expected, repairable, or error"
             "  doctor --compact   rebuild the derived store in place (v3 layout) and drop the legacy DBIs"
             "  vocab compile SOURCE --prefix P [--iri I] [--out F] | check [PREFIX]   compile a Turtle / RDF-XML vocabulary to a deterministic vocab.<P> context, or check sources and round trip"
             "             --author NAME --url URL --rdf-format turtle|xml   who the compiled vocabulary is attributed to, its source URL and its input format"
             "  sparql QUERY | -f|--file FILE [--context C] [--limit N]   read-only SPARQL query (SELECT/ASK/CONSTRUCT/DESCRIBE) over TriG projection"
             "  view export --view NAME|EDN --notation ID [--out FILE]   specIR spec YAML of a view (statechart, uml-class, component, activity); FILE stays under the project root"
             "  graph data [--relation R] [--kind K] [--limit N] | cycles [--relation R] [--limit N]   the propositions as a node/link graph (the same `/api/graph` serves) or the relation cycles"
             "  graph node ID | edges-from NODE | edges-to NODE | neighbors NODE [--relation R] | descendants NODE --relation R   one node with what leaves and reaches it, the propositions of a node, its neighbors, or the transitive closure of a relation"
             "  graph parent NODE --relation R | roots --relation R   the nodes that reach NODE in one step over R, or the tops of R (nodes that reach another one and that nobody reaches)"
             "  graph find TEXT [--kind K] [--limit N]   the nodes whose ID or label holds TEXT, case insensitive, best match first"
             "  search QUERY… [--k N] [--class C] [--ranker bm25|embedding|hybrid]   ranked search over the graph's terms: [{:id :title :score :tags :ranker}]; hybrid (BM25 + embeddings) by default when the optional adapter is active (bb embeddings-env), else bm25; --class keeps terms that are, descend from, or are instances of C"
             "  search --eval FILE [--k N] [--class C]   evaluate the search against a YAML question set: {n hit-at-1 hit-at-k mrr tag-hit-at-k}"
             "  related A | rel A B | common A B   the anchored evaluator: symbols resolve to graph terms (exact name, else declared title/label; ambiguous exit 2, missing exit 1 with suggestions), then the graph traversals"
             "  check A [--context C] | next A [--advance [--event E]]   facts about A with their operational value (SHACL, against the shapes of context C) | A's state in its SCXML machine and the events it accepts; --advance takes the transition (revertible with history revert)"
             "  anchors | anchor add | derive   retired evaluator stubs: they answer cli/usage naming their replacement (declare anchors, declare add, generated)"
             "  graph path FROM TO [--relation R] [--directed] | order [--relation R] | components [--relation R] | similar ID [--relation R] [--limit N]   shortest path, dependency layers, components/isolated, or nodes sharing targets"
             "  graph export [-o FILE] [--relation R]   the whole graph as the portable node-link map (nodes/links: what a graph UI consumes), or write it under the project root"
             "  models list [--counts] | show NAME | check [NAME]   the (def-projection …) models the project declares (--counts adds how many documents each links and reads), the rules of one, or whether the documents they link round-trip"
             "  models add-field NAME TERM --key K --placement frontmatter|title|section [--title T]   make a projection read a field its shape already declares"
             "  models remove-field NAME TERM   stop a projection from reading a field (its shape keeps the property), rolled back if no one would read a required one"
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
             "  fields get DOC PATH · fields set|create|update DOC PATH VALUE"
             "                              read or write one field of a linked projection document"
             "  history list [--group G] [--actor A] [--path P] [--since ISO] · history show ID"
             "                              the provenance activities every write records (refs/kimun/activities)"
             "  history revert ID | --group G [--actor A] [--reason R]"
             "                              revert activities LIFO; a conflict writes nothing"
             "  edit FILE --edits EDN|-f FILE --expected-hash H [--actor A] [--reason R] [--group G]"
             "                              apply [{:old s :new s}] replacements to FILE atomically (hash-checked; an activity, revertable)"
             "  declare read [FILE…] [--declared-only]   evaluate declaration files (Clojure; none: the *.clj under kimun/) as one project and show their propositions, and the ones their (reading …) readers read from the project files; --declared-only runs no reader"
             "  declare add --to FILE 'FORM' [--context NAME [--require NS]...]   append one form to a declaration file if the set still evaluates and the form is new (--context creates the file, requiring each NS: vocab.X under the alias X); one of the two writes of the group"
             "             [--by NAME] [--entry NAME]   the author the form is signed with (default $KIMUN_AUTHOR, else git user.name, else kimun-<entry>)"
             "  declare remove --to FILE 'FORM'                  take that same top-level form out of the file if the project still evaluates without it; git keeps the history"
             "  declare anchors [FILE…] [--since COMMIT]   resolve the (at …) anchors of declarations against the files; with a commit (or the pointer of a store here) git says what changed; read-only"
             "  declare terms [FILE…]       every term of the declarations with how many propositions name it and its dotted ancestors (implicit ones marked); read-only"
             "  declare about TERM [FILE…] [--exact] · about --path PATH [FILE…]   the propositions where TERM (or a more specific one) appears; or what is known of a project file (anchors on it, (files …) patterns that reach it); read-only"
             "             · about --proposition ID   one proposition by canonical ID and the ones that reference it"
             "  declare members 'PATTERN'   the project files (from the project root) (git's, else the directory's) a (files PATTERN) node reaches, expanded now; read-only"
             "  declare generate [--check]  run the recipes of (generated PATH RECIPE) and write each generated document (atomic; never under kimun/, .git/ or .kimun/; if a recipe fails, none); --check writes nothing and exits 3 if any differs"
             "  declare preview [PATH…]     preview the text of (generated PATH RECIPE) in memory without writing; optional PATH filters to those declared recipes"
             "  grep PATTERN [--glob G]... [--literal] [--ignore-case] [--context N] [--limit N]   search project file contents (regex unless --literal; git-ignored and binary files skipped; read-only)"
             "  code catalog                list the read-only Clojure SDK (`sdk/*`) for Code Mode"
             "  code eval CODE              evaluate a read-only Clojure expression in an isolated SCI subprocess (`sdk/*`, 5000 ms timeout, 64 KiB cap; pass `--` before expressions starting with `-`)"
             "  serve [--port N] [--host H] [--token T] [--cors] [--max-body BYTES]   HTTP API over the commands (default 127.0.0.1:8787; a non-loopback --host or --cors needs a token; routes are confined to the project)"
             "                              --token (or $KIMUN_SERVE_TOKEN) requires `Authorization: Bearer TOKEN`"
             "  mcp [--extension CMD]…      MCP server over stdio (JSON-RPC, one message per line): declare, stores, code, eval, plugins, types, models, graph and sexpr commands as tools; each --extension CMD is an MCP server over stdio whose tools are mounted too (docs/v2/06, section mcp)"
             "  pod install [--version V]   install the tree-sitter pod of release V (default: this kimun's) into ~/.kimun/pods/<version>/<platform>/, verified against SHA256SUMS and MANIFEST.edn; a project that vendors kimun runs this (or sets KIMUN_POD); --version is rewritten to --pod-version inside this group"
             "  pod path                    which pod the lookup resolves ($KIMUN_POD → user cache → checkout dev build → bundle lib/) and why"
             "  pdf blocks FILE             extract a PDF's text blocks (page, bbox, kind, text); writes nothing"
             "  pdf ingest FILE [--dir DIR] write <name>.pdf.md (derived projection of FILE) next to FILE or under DIR, through the activity funnel; the PDF stays the authority"
             "  resident [status|stop|start]  inspect, stop, or start the per-project resident session server"
             "             --root PATH --socket FILE --lock FILE --idle-ms MS   where the project root and the resident socket, lock and idle timeout are"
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

(defn group-names
  "Every command group of `base`: the ones of `groups` and the ones `base` adds."
  [base]
  (keys (merge groups (:groups base))))

(defn- format-of
  "The `--format` value present in raw `argv`, for rendering parse errors."
  [argv]
  (let [v (second (drop-while #(not= "--format" %) argv))]
    (if (contains? args/formats v) v "json")))

(defn- route [{:keys [args opts]} ctx argv groups]
  (let [[group sub] args]
    (cond
      (or (empty? argv) (:help opts) (= "help" group))
      (env/ok "help" {:data {:usage usage}})

      (or (:version opts) (= "version" group))
      (env/ok "version" {:data (version-data)})

      (contains? groups group)
      ((groups group) sub (vec (drop 2 args)) opts ctx)

      (and (string? group) (str/starts-with? (str/triml group) "("))
      (lazy-call 'kimun.session-command.interface/eval-command (vec args) opts ctx)

      :else
      (or (lazy-call 'kimun.session-command.interface/dispatch-governed group sub (vec (drop 2 args)) opts ctx)
          (env/failure :eval/not-available
                       (str "the evaluator surface (kimun " (str/join " " args) ") is not a known group or governed plugin; known groups: " (str/join ", " (sort (keys groups))))
                       {:tokens (vec args)}
                       6)))))

(defn- rewrite-pod-version
  "`--version` means this CLI's version everywhere except inside the `pod`
   group, where `pod install --version V` names the release to install from
   (docs/v2/06 pod group): rewrite it to `--pod-version` before parsing so
   the global boolean `--version` does not swallow it. Tokens after `--`
   are positional and pass through untouched."
  [argv]
  (if (not= "pod" (first argv))
    argv
    (loop [xs (seq argv) out [] sep? false]
      (if-not xs
        out
        (let [t (first xs)]
          (cond
            sep? (recur (next xs) (conj out t) true)
            (= "--" t) (recur (next xs) (conj out t) true)
            (= "--version" t) (recur (next xs) (conj out "--pod-version") false)
            (str/starts-with? t "--version=") (recur (next xs) (conj out (str "--pod-version=" (subs t 10))) false)
            :else (recur (next xs) (conj out t) false)))))))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting. Every error becomes a
   failure envelope through `kimun.command.errors/wrap`. `base` is what the
   calling base adds: `:sdk`, the symbol of the var with the SDK of its sessions,
   `:service`, what the process that runs the command shares with it (nil: none),
   and `:groups`, its own command groups (same shape as `groups`)."
  [argv env cwd base]
  (let [argv (rewrite-pod-version (vec argv))
        parsed (errors/wrap #(args/parse argv env group-specs))]
    (if (false? (:ok parsed))
      {:envelope parsed :fmt (format-of argv)}
      (let [ctx {:env env :cwd cwd :sdk-var (:sdk base) :service (:service base)}
            envelope (errors/wrap #(route (assoc-in parsed [:opts :sdk] (sdk-of (:sdk base)))
                                          ctx argv (merge groups (:groups base))))
            help? (= "help" (:command envelope))]
        {:envelope envelope
         :fmt (if help? "text" (get-in parsed [:opts :format]))
         :debug (boolean (get-in parsed [:opts :debug]))}))))
