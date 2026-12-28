(ns kimun.surface.core
  "What the command line offers, as data: the usage text, the version of the running
   product and the global options. The client answers `--help` and `--version` from it, and
   the commands render the same."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(def formats
  "Accepted values of `--format`."
  #{"json" "edn" "text" "md" "yaml" "ast"})

(def global-specs
  "babashka.cli spec of the global options; each command group adds its own."
  {:store   {:ref "PATH" :desc "Store directory (.kimun or its project dir)"}
   :format  {:ref "FMT" :desc "Output format: json | edn | text | md | yaml | ast" :default "json" :validate formats}
   :actor   {:ref "NAME" :desc "Actor recorded in transactions (default $KIMUN_AUTHOR, else git user.name)"}
   :debug   {:desc "Print the stacktrace of an unexpected error to stderr" :coerce :boolean}
   :wait    {:desc "When another process is writing the store, wait for it instead of failing with store/busy" :coerce :boolean}
   :help    {:desc "Show usage (of the group or command it follows)" :alias :h :coerce :boolean}
   :version {:desc "Show version" :coerce :boolean}})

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
             "getting started (there is no init: a project is its kimun/*.clj files):"
             "  start   in an existing project, with nothing written yet: `kimun grep PATTERN` and `kimun declare members 'docs/**/*.md'`;"
             "          then write kimun/NAME.clj with a (reading …) and run `kimun declare read` (README, «A project that already exists»)"
             ""
             "publications (ES: publicación) — what the project said before: kimun writes one each time it reads the project after its sources changed"
             "  publications                 list them, oldest first: number (1 is the first), when, the commit git was at, batch; they start when the database of the project was created"
             "  publications show PUB [--context C] [--about NAME]   what the project said at publication PUB (its number, its batch or the start of its commit): each statement, its context and the files it was read from"
             "             with no option only what was read from project files; --context C every statement of that context; --about NAME the ones naming a term, a relation or a file"
             "  publications diff FROM TO [--context C] [--about NAME]   what changed between two publications: statements that appeared, disappeared, or gained or lost a source file, and the files whose change caused it"
             "             in eval: (publications) · (publication 2 {:context \"qa\"}) · (publication-diff 1 2); every SDK form is listed by `kimun eval '(sdk-catalog)'`"
             ""
             "kernel & plugins:"
             "  eval [EXPR | -f FILE | --stdin] [--memory|--engine ENGINE] [--read-only] [--no-reading] [--tolerant]   evaluate Clojure / Datalog / SDK S-expressions over kernel DB; a bare '(...)' is eval"
             "  repl [--memory|--engine ENGINE]   stateful interactive Clojure S-expression REPL on stdin/stdout"
             "  plugins [list | show NAME]    list or inspect active baseline and project-governed plugins (`kimun/plugins/*.clj`)"
             "  types list | check [FILE…] | compact [PATH…] [--cluster] [--min-run N]  universal typing & AST compaction"
             "  pkg check [--ring N] | list [--ring N] | new --ring <1|2|3|4> <id> [--dir DIR] [--prefix P] [--iri I] [--quarantine --retire-when C] [--overwrite]   validate pkg.edn manifests, list in ring order, or scaffold per-ring package"
             "  pkg init <name> [--kind clj|ui] [--dir DIR] [--no-lean]   generate a complete governed plugin repository (packages/, kimun.lock.edn, formal/lean, CI, hook, AGENTS.md)"
             "             pkg init --kind clj|ui [--dir DIR] [--no-lean] [--lean] · pkg init --overwrite --quarantine --retire-when CRITERIA   refuse to overwrite, run the Lean proofs, mark generated, or set the retirement condition"
             "  doctor [--strict] [--full] [--only expected|repairable|error]   unified project diagnostics classifying findings into expected, repairable, or error, one per cause (--full: one per case)"
             "  vocab compile SOURCE --prefix P [--iri I] [--out F] | check [PREFIX]   compile a Turtle / RDF-XML vocabulary to a deterministic vocab.<P> context, or check sources and round trip"
             "             --author NAME --url URL --rdf-format turtle|xml   who the compiled vocabulary is attributed to, its source URL and its input format"
             "  sparql QUERY | -f|--file FILE [--context C] [--limit N]   read-only SPARQL query (SELECT/ASK/CONSTRUCT/DESCRIBE) over TriG projection"
             "             sparql 'SELECT ?a ?r ?b WHERE { ?a ?r ?b } LIMIT 5'   a name an answer shows goes between <>: { ?a <context/relation> <Term> }"
             "  view export --view NAME|EDN --notation ID [--out FILE]   specIR spec YAML of a view (statechart, uml-class, component, activity); FILE stays under the project root"
             "  graph data [--relation R] [--kind K] [--limit N]   the propositions as a node/link graph (the same `/api/graph` serves)"
             "  graph cycles [--relation R] [--limit N]   the cycles of the relations"
             "  graph node ID               one node with what leaves and reaches it"
             "  graph edges-from NODE       the propositions whose subject is NODE"
             "  graph edges-to NODE         the propositions whose object is NODE"
             "  graph neighbors NODE [--relation R]   the nodes joined to NODE"
             "  graph descendants NODE --relation R   the transitive closure of a relation from NODE"
             "  graph parent NODE --relation R   the nodes that reach NODE in one step over R"
             "  graph roots --relation R    the tops of R (nodes that reach another one and that nobody reaches)"
             "  graph find TEXT [--kind K] [--limit N]   the nodes whose ID or label holds TEXT, case insensitive, best match first"
             "  search QUERY… [--k N] [--class C] [--ranker bm25|embedding|hybrid]   ranked search over the graph's terms: [{:id :title :score :tags :ranker}]; hybrid (BM25 + embeddings) by default when the optional adapter is active (bb embeddings-env), else bm25; --class keeps terms that are, descend from, or are instances of C"
             "  search --eval FILE [--k N] [--class C]   evaluate the search against a YAML question set: {n hit-at-1 hit-at-k mrr tag-hit-at-k}"
             "  related A                   what A is joined to; symbols resolve to graph terms (exact name, else declared title/label; ambiguous exit 2, missing exit 1 with suggestions)"
             "  rel A B                     how A and B are related"
             "  common A B                  what A and B have in common"
             "  check A [--context C]       facts about A with their operational value (SHACL, against the shapes of context C)"
             "  next A [--advance [--event E]]   A's state in its SCXML machine and the events it accepts; --advance takes the transition (revertible with history revert)"
             "  anchors                     retired: answers cli/usage naming `declare anchors`"
             "  anchor add                  retired: answers cli/usage naming `declare add`"
             "  derive                      retired: answers cli/usage naming its replacement (generated)"
             "  graph path FROM TO [--relation R] [--directed]   shortest path"
             "  graph order [--relation R]  dependency layers"
             "  graph components [--relation R]   components and isolated nodes"
             "  graph similar ID [--relation R] [--limit N]   nodes sharing targets"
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
             "  declare about TERM [FILE…] [--exact] · about --path PATH [FILE…]   the propositions where TERM (or a more specific one) appears; or what is known of a project file (anchors on it, (files …) patterns that reach it, the term that is that path); read-only"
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
             "  --actor NAME    actor recorded in transactions (default $KIMUN_AUTHOR, else git user.name)"
             "  --debug         print the stacktrace of an unexpected error to stderr"
             "  --wait          if another process is writing the store, wait for it (default: fail with store/busy)"
             ""
             "exit codes: 0 ok · 1 missing · 2 ambiguous · 3 rejected · 4 conflict · 5 store · 6 usage · 7 capability · 70 unexpected"]))

(def ^:private entries
  "The commands of `usage`, each with its continuation lines: `{:group :signature :lines}`."
  (delay
    (->> (str/split-lines usage)
         (take-while #(not= "options:" %))
         (reduce (fn [out line]
                   (cond
                     (re-matches #"  [a-z].*" line)
                     (let [[_ group signature] (re-find #"^  (\S+)(.*?)(?:\s{3,}|$)" line)]
                       (conj out {:group group :signature signature :lines [line]}))
                     (and (seq out) (str/starts-with? line "   "))
                     (update-in out [(dec (count out)) :lines] conj line)
                     :else out))
                 []))))

(defn- about
  "The part of `usage` about `group`, narrowed to subcommand `sub` when one of its entries
   names it; nil when `usage` has no such group."
  [group sub]
  (when-let [of-group (seq (filter #(= group (:group %)) @entries))]
    (let [named (when sub
                  (let [word (re-pattern (str "(?<![\\w-])" (java.util.regex.Pattern/quote sub) "(?![\\w-])"))]
                    (seq (filter #(re-find word (:signature %)) of-group))))]
      (str/join "\n" (cons "usage: kimun …" (mapcat :lines (or named of-group)))))))

(defn help
  "What a command line asking for help is answered, given its positionals: the part of
   `usage` about its group and subcommand (`help GROUP [SUB]` alike), else the whole of it."
  [args]
  (let [[group sub] (if (= "help" (first args)) (rest args) args)]
    (or (about group sub) usage)))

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
