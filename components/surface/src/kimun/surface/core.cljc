(ns kimun.surface.core
  "What the command line offers, as data: the first screen of the help, by what one wants
   to do; the help of each group (its commands, its options, an example that runs); the
   version of the running product and the global options. The client answers `--help` and
   `--version` from it, and the commands render the same."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.surface.specs :as specs]))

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

(def output-takers
  "The commands that write their result to the FILE of `-o`/`--output`, as the first
   positionals of their command line. Every other command of kimun refuses the option:
   it would print its answer and write nothing."
  #{["extract"] ["render"] ["graph" "export"]})

(defn format-of
  "The `--format` a raw `argv` asks for (`--format V` or `--format=V`), for a command line
   that could not be parsed; json when it names none, or one that does not exist."
  [argv]
  (let [v (some (fn [[t following]]
                  (cond (= "--format" t) following
                        (str/starts-with? (str t) "--format=") (subs t 9)))
                (partition 2 1 [nil] (take-while #(not= "--" %) argv)))]
    (if (contains? formats v) v "json")))

(def ^:private exit-codes
  "exit codes: 0 ok · 1 missing · 2 ambiguous · 3 rejected · 4 conflict · 5 store · 6 usage · 7 capability · 70 unexpected")

(def ^:private global-options
  ["options of every command:"
   "  --store PATH    store directory (.kimun or its project dir); else $KIMUN_STORE, else walk-up"
   "  --format FMT    json (default) | edn | text | md | yaml | ast"
   "  --actor NAME    actor recorded in transactions (default $KIMUN_AUTHOR, else git user.name)"
   "  --debug         print the stacktrace of an unexpected error to stderr"
   "  --wait          if another process is writing the store, wait for it (default: fail with store/busy)"
   "  -o/--output FILE   only `extract`, `render` and `graph export`: write the result to FILE; any other command refuses it (exit 6) and writes nothing: redirect its answer, `kimun eval '(summary)' > FILE`"
   "  -f/--file FILE     read the input/query from a file"])

(def ^:private topics
  "The help of each group, in the order `help all` lists them: `:about` what it is for,
   `:lines` its commands (each with its continuation lines), `:example` a command line that
   runs as written in any project (or `:no-example`, why it has none), `:notes` what a
   newcomer needs besides, and what the group does not do yet. `start` is a topic, not a
   group."
  [{:group "start"
    :about "how to start: there is no init, a project is its kimun/*.clj files"
    :lines ["  start   in an existing project, with nothing written yet: `kimun grep PATTERN` and `kimun declare members 'docs/**/*.md'`;"
            "          then write kimun/NAME.clj with a (reading …) and run `kimun declare read` (README, «A project that already exists»)"]
    :example "kimun declare read"
    :notes ["a wiki in Markdown: docs/guia-wiki.md of the kimun repository says how to declare what each section claims and how to ask what contradicts what (package wiki/core, mounted in kimun.lock.edn)"
            "then: `kimun --help` lists what to ask by what you want to do"]}
   {:group "declare"
    :about "what the project says today: its declarations (kimun/*.clj) and what their (reading …) readers read from the project files; add and remove are its two writes"
    :lines ["  declare read [FILE…] [--declared-only]   evaluate declaration files (Clojure; none: the *.clj under kimun/) as one project and show their propositions, and the ones their (reading …) readers read from the project files; --declared-only runs no reader"
            "  declare add --to FILE 'FORM' [--context NAME [--require NS]...]   append one form to a declaration file if the set still evaluates and the form is new (--context creates the file, requiring each NS: vocab.X under the alias X); one of the two writes of the group"
            "             a statement named in FORM by the start of its id (prop:9010cb56fe26, six characters or more) is written with the id whole, under :expanded; a start that names no statement the project says now, or several, is refused and nothing is written"
            "             [--by NAME] [--entry NAME]   the author the form is signed with (default $KIMUN_AUTHOR, else git user.name, else kimun-<entry>)"
            "  declare remove --to FILE 'FORM'                  take that same top-level form out of the file if the project still evaluates without it; git keeps the history"
            "  declare anchors [FILE…] [--since COMMIT]   resolve the (at …) anchors of declarations against the files; with a commit (or the pointer of a store here) git says what changed; read-only"
            "  declare terms [FILE…]       every term of the declarations with how many propositions name it and its dotted ancestors (implicit ones marked); read-only"
            "  declare about TERM [FILE…] [--exact] [--as-of DATE] [--standing] · about --path PATH [FILE…]   the propositions where TERM (or a more specific one) appears; or what is known of a project file (anchors on it, (files …) patterns that reach it, the term that is that path); read-only; with --standing, only what stands: no statement another one :replaces and none not in force, and :not-in-force says how many were left out, each with why and what replaces it"
            "             · about --proposition ID   one proposition by its ID (whole, or its first 6 characters or more: a text answer shows 12) and the ones that reference it"
            "             TERM and --proposition also answer :properties: of a statement, :brought, what it brings by how it was said ({:property :value}: context, how, reader or by, declared-at, source with its :parts, source-language, said-since with its :publication),"
            "             apart from :written, what somebody wrote about it ({:property :value :by :declared-at :since :id}: the statements whose A is it; :by nil is a form nobody signed); of a name, :written and, when statements were written under it, :origin"
            "             --path and --proposition also answer :backing, what backs it down to the source: {:of :file :part :lines :text :status :since …} each, :lines the first and last line counted from 1 (`declare anchors` counts from 0 and leaves the last out; each answer says how it counts under :lines-counted),"
            "             :text what those lines say now and :since the publication since which the project says it without interruption ({:n :at :commit}: the first time kimun read it so, and the commit git was at); --proposition adds :certainty, how it stands"
            "             :since is read from the database kimun keeps of the project and about writes nothing: without a database there is no :since, and the last publication is the last time `kimun eval` or `kimun publications` read the project"
            "             a statement of the answer that is not in force today (--as-of DATE: on that date) is still answered, and :not-in-force says which and why ({:as-of :count :rules :statements}, each with :why and, in one sentence, :because); in text, a column `in force`"
            "  declare without --path PATH [--part EDN] [--proposition ID]   if that file (or one part of it) stopped saying it: each fact it backs, whether it would be left without backing or would still be backed, and by which other source (file, part, lines, text); read-only"
            "             it is a count over the backings kimun already knows (the :backing of `about`): the ones that source gives are left out and what is left of each fact is counted. It reads nothing again, writes nothing, runs no rule (shape),"
            "             does not say whether a statement is true or would be accepted, and tries no new statement. PATH is relative to the project root; --part is the :part an answer shows, as EDN: '[[\"Title\" \"Section\"] {:type :paragraph, :n 1}]';"
            "             --proposition keeps one fact. Under :facts, :answer is :still-backed (with :remaining, the backings left) or :without-backing; :silenced are the backings that source gives now"
            "  declare sharing NAME=VALUE… [--as-of DATE]   the statements that have every one of those properties: a context is the properties a series of statements share; read-only. The ones not in force are answered too, marked as in `about`"
            "             NAME is a property a statement brings by how it was said (context, how, by, reader, declared-at, source, source-language, said-since) or a relation somebody wrote about it (vocab.dcterms/subject, or dcterms/subject);"
            "             `about --proposition ID` lists the ones of one statement as NAME and VALUE under :properties, {:brought [row] :written [row]}. said-since=N is the number of a publication. It runs no rule and says nothing of whether a statement holds"
            "  declare members 'PATTERN'   the project files (from the project root) (git's, else the directory's) a (files PATTERN) node reaches, expanded now; read-only"
            "  declare generate [--check]  run the recipes of (generated PATH RECIPE) and write each generated document (atomic; never under kimun/, .git/ or .kimun/; if a recipe fails, none); --check writes nothing and exits 3 if any differs"
            "  declare preview [PATH…]     preview the text of (generated PATH RECIPE) in memory without writing; optional PATH filters to those declared recipes"]
    :example "kimun declare about --path README.md"
    :notes ["names for `about`: `kimun declare terms` · the ID of `about --proposition` is the :id every answer shows"
            "read `about` and `without` with --format text: one row per statement and per backing, ids shortened to 12 characters (--proposition and every form of eval that takes prop:ID take them so). json and edn bring the same as data, with the text under :report"
            "in eval: (about NAME) · (about-path PATH) · (anchors {:path PATH}) · (q {:r REL :context C}) · why a statement holds: (backing {:node \"prop:ID\"}) · (certainty \"prop:ID\") · if a source went silent: (backing-without {:path PATH})"
            "a statement the project no longer says: `about --proposition ID` has no results and its :certainty is {:state :not-said :said-since :last-said :stopped-at :history}, or :never-said when no publication said it. Not said is that no source says it now, not that it is false"
            "what backed it then is under :last-backing {:publication :backing}: the part, the lines and the text of each source at the last publication that said it, read from the file as it was at the commit of that publication. In eval: (backing {:node \"prop:ID\" :publication N})"
            "index a statement (say of what it speaks, through which channel it arrived, until when it holds): a property is one more statement, whose A is the statement it is about, prop:ID (in the file the id goes whole, 64 characters; `declare add` writes it whole from its start), or the name of a context."
            "  It has its own author, `declare add --by NAME` signs it, and it changes no id. Each with the relation of a vocabulary kimun brings (declare add --require vocab.X), or of kimun's own, vocab.kimun, where none has one:"
            "    of what it speaks         (dcterms/subject prop:ID TOPIC)                                          vocab.dcterms"
            "    the language it is in     (dcterms/language prop:ID \"es\")                                          vocab.dcterms; the language of the SOURCE (Markdown, YAML…) is not written: kimun deduces it from the kind of file"
            "    through which channel     (kimun/channel prop:ID CHANNEL)                                          vocab.kimun; a document read, the output of a script, a direct question to a client: the names are yours"
            "    deprecated                (owl/deprecated prop:ID true)                                            vocab.owl"
            "    holds until a date        (prov/invalidatedAtTime prop:ID #xsd/dateTime \"2027-06-01T00:00:00Z\")    vocab.prov"
            "    replaced by another       (dcterms/isReplacedBy prop:ID prop:NEW-ID)                               vocab.dcterms"
            "    holds while another does  (kimun/validWhile prop:ID prop:OTHER-ID)                                 vocab.kimun"
            "    part of (between names)   (skos/broader qa deployment)                                             vocab.skos; QA is a more specific part of deployment"
            "    outweighs, in a clash     (kimun/outweighs THIS THAT)                                              vocab.kimun; between whatever the base compares: sources, channels, subjects, contexts, statements"
            "    a rule without exception  (kimun/absolute prop:RULE-ID true)                                       vocab.kimun"
            "  when it was said is never written: it is the publication where kimun saw it (said-since). `about --proposition ID` answers them all, `about NAME` what is said about a context, `sharing` the statements that share some."
            "  read when kimun judges: deprecated, holds until, replaced by and holds while. A statement that is not in force is not counted by any rule, and when it is the one that says a rule, (rdf/type NAME sh/NodeShape), that rule does not judge:"
            "    deprecated and replaced by count from the publication where kimun saw them (replaced by, only while the new one is in force); holds until, once the date asked reaches it; holds while, when the other one is not in force or not said."
            "    Nothing is deleted and not in force is not false: it is still said, `about`, `sharing` and (q …) still answer it, marked, and `check`, (validate-shapes) and (operational-value) say which were left out, by which property, who wrote it and since which publication."
            "    Which ones today: `kimun eval '(not-in-force)'`. As it was on a date: --as-of DATE on check, about and sharing, {:as-of \"DATE\"} in eval. Take the property back with `declare remove` and it counts again. About a NAME they are not read: write them about the statement"
            "  not yet: of what it speaks, the language, the channel, part of, outweighs and without exception are not read when kimun judges; a rule is judged with the facts of every context, whatever they speak of"
            "not yet: there is no way to try a statement without writing it. `declare add` writes the file, and no rule (shape) is checked when adding: check afterwards with `kimun eval '(validate-shapes)'` and take it back with `declare remove`"]}
   {:group "publications"
    :about "what the project said before (ES: publicación): kimun writes a publication each time it reads the project after its sources changed"
    :lines ["  publications                 list them, oldest first: number (1 is the first), when, the commit git was at, batch; they start when the database of the project was created"
            "  publications show PUB [--context C] [--about NAME]   what the project said at publication PUB (its number, its batch or the start of its commit): each statement, its context and the files it was read from"
            "             with no option only what was read from project files; --context C every statement of that context; --about NAME the ones naming a term, a relation or a file"
            "  publications diff FROM TO [--context C] [--about NAME]   what changed between two publications: statements that appeared, disappeared, or gained or lost a source file, and the files whose change caused it"
            "             in eval: (publications) · (publication 2 {:context \"qa\"}) · (publication-diff 1 2); every SDK form is listed by `kimun eval '(sdk-catalog)'`"]
    :example "kimun publications show 1"
    :notes ["read them with --format text: one row per publication or per statement, ids shortened to 12 characters, which `kimun declare about --proposition ID` and every form of eval that takes prop:ID take. json and edn bring the same as data, with the text under :report"
            "since when a statement is said and by which source, in one answer: `kimun declare about --proposition ID` (:backing, each with :since; :certainty with :said-since, or :stopped-at when it is no longer said)"
            "when it lost a source: `publications diff FROM TO --about NAME` between each pair; :commit of the later one is the revision that caused it"
            "not yet: checking a rule (shape) as the facts were at a publication. There is no `publications check`; `show PUB --context C` gives the statements to judge by hand. `kimun check --as-of DATE` is another thing: what the project says now, with the validity it had on that date"]}
   {:group "stores"
    :about "whether the files are as kimun last saw them: what git says changed, the state of the anchors in those files, and the pointer «looked up to this commit»"
    :lines ["  stores health [--full]      verdict: ok | degraded (run: …) | needs-human (inspect: …); opens only what git says changed since the pointer"
            "  stores sense [--once] [--full]   one read-only observation: structured signals; opens only what git says changed since the pointer (--full: every document)"
            "  stores changed [--since COMMIT]   what git says changed since COMMIT (default: the pointer) and the state of the marks in those files; read-only"
            "  stores seen [--set COMMIT]   the pointer \"looked up to this commit\" (seen.edn): read it, or move it (COMMIT; HEAD is one); writes only seen.edn"
            "  stores heartbeat [--interval SECONDS] [--beats N] [--full]   repeat that observation; NDJSON stream on stdout, writes nothing"]
    :example "kimun stores changed --since HEAD"
    :notes ["`stores changed` with no --since needs the pointer: `kimun stores seen --set HEAD` creates it"
            "to show that nothing was modified: `stores changed --since HEAD` answers :dirty false and no files; `kimun history list` is what kimun itself wrote"]}
   {:group "history"
    :about "what kimun itself wrote in the project (the activities every write records) and how to undo it"
    :lines ["  history list [--group G] [--actor A] [--path P] [--since ISO] · history show ID"
            "                              the provenance activities every write records (refs/kimun/activities)"
            "  history revert ID | --group G [--actor A] [--reason R]"
            "                              revert activities LIFO; a conflict writes nothing"]
    :example "kimun history list"
    :notes ["an empty list: kimun has written nothing in this project"]}
   {:group "eval"
    :about "evaluate forms over the live project: queries (q, d-q), the SDK (validate-shapes, certainty, anchors, export-rdf, sparql, …) and plain Clojure"
    :lines ["  eval [EXPR | -f FILE | --stdin] [--memory|--engine ENGINE] [--read-only] [--no-reading] [--tolerant]   evaluate Clojure / Datalog / SDK S-expressions over kernel DB; a bare '(...)' is eval"]
    :example "kimun eval '(summary)'"
    :notes ["the forms, one per line: `kimun help forms` · one category, or the forms that mention a word, with their whole description and an example: `kimun help forms WORD` (`kimun help forms rdf`)"
            "the same as data: (sdk-catalog) · (sdk-catalog \"WORD\") · (help) lists only the forms of the kernel"
            "common ones: (q {:r REL :a A :b B :context C}) · (validate-shapes) · (certainty \"prop:ID\") · (backing {:node \"prop:ID\"}) · (anchors {:path PATH}) · (export-rdf {:format :trig :contexts [\"C\"]}) · (publications)"
            "exit code: eval exits 0 when the form ran, whatever its value says. (validate-shapes) with :conforms false and (operational-value ID) with :value :false exit 0: plugins, guards and check read that value. A command that exits 3 on a violation: `kimun check NAME --context C`, `kimun check`"
            "to keep an answer in a file: `kimun eval '(summary)' > FILE`. eval refuses -o FILE (exit 6) and writes nothing. The RDF export as a document alone: `kimun graph export --rdf trig --format text > FILE`"
            "not yet: trying a statement inside a context without writing it. --memory keeps the files and the database untouched, but what (assert-prop R A B) adds lands in the context kimun.session, not in a context of the project"]}
   {:group "sparql"
    :about "query in a standard language: read-only SPARQL over the RDF (TriG) projection of the project"
    :lines ["  sparql QUERY | -f|--file FILE [--context C] [--limit N]   read-only SPARQL query (SELECT/ASK/CONSTRUCT/DESCRIBE) over TriG projection"
            "             sparql 'SELECT ?a ?r ?b WHERE { ?a ?r ?b } LIMIT 5'   a name an answer shows goes between <>: { ?a <context/relation> <Term> }"]
    :example "kimun sparql 'SELECT ?g ?a ?r ?b WHERE { GRAPH ?g { ?a ?r ?b } } LIMIT 5'"
    :notes ["each context is a named graph: `GRAPH ?g { … }` says which context an answer comes from and --context C asks one; with neither, the contexts are mixed"
            "the RDF itself, as a document to keep: `kimun graph export --rdf trig --format text > FILE` · as data: `kimun eval '(export-rdf {:format :trig})'` · in eval: (sparql QUERY {:contexts #{\"C\"}})"
            ":looked says what the query ran on. :lost counts the parts of the project that have no RDF rule, so the query did not see them, and :lost-what says which by kind and reason, with the id of one; every one of them: `kimun eval '(:lost (export-rdf {:format :trig}))'`"]}
   {:group "check"
    :about "the knowledge base: with no name, everything the project says, in three parts (structure, backing, rules); with a name, the facts about one term under the rules (SHACL shapes) of a context. It does not look at the installation: `kimun doctor`"
    :lines ["  check [--strict] [--full] [--only expected|repairable|error] [--as-of DATE]   the whole base, each finding expected, repairable or error, one per cause (--full: one per case), under its part:"
            "                              structure, can the base be read: declarations and their readers, packages, what git versions (kimun.include.edn), models, generated documents"
            "                              backing, does what is said still have its source: anchors that moved or were lost, [[links]] that lead nowhere"
            "                              rules, does what is said hold: every rule (SHACL shape) and type, judged with the facts of all contexts together, except the statements not in force"
            "                              exit 3 (check/failed) on an error, with --strict on a repairable one too; exit 7 (check/unavailable) when the installation lacks what a part needs, which is no finding: it names `kimun doctor`; exit 0 otherwise"
            "  check A [--context C] [--as-of DATE]   facts about A with their operational value (SHACL, against the shapes of context C): :true, :false, :unknown (no shape in force covers it), :not-in-force (the fact is not judged) or :unavailable (no SHACL engine)"
            "                              exit 3 (check/violated, as check with no name) when a fact is :false, the same answer under :error :data; exit 0 otherwise. Each result says under :shape-context the context of its rule: a fact that is :unknown with :shapes [] can bring results of the rules of other contexts, which did not judge it in C"
            "                              not in force: a fact or a rule somebody wrote as deprecated, expired, replaced or valid while another was (`kimun help declare` gives the forms) is left out: the fact is not counted and answers :not-in-force, the rule does not judge."
            "                              Nothing is left out in silence: the answer says how many and which under :not-in-force, each with the property, who wrote it and since which publication, and in text. Not in force is not false, and nothing is deleted"
            "                              --as-of DATE: as it was on a date, 2026-06-01 (the whole day, UTC) or an instant 2026-06-01T12:00:00Z; today without it. Deprecated and replaced count from the publication where kimun saw them, and a statement kimun saw only later is not counted on that date."
            "                              It judges what the project says NOW with the validity of that date: what it said then and no longer says is not brought back (`kimun publications`); a past date needs the database of publications (exit 7 without one)"]
    :example "kimun check"
    :notes ["one term needs a term of your project (`kimun declare terms` lists them): `kimun check NAME --context C`"
            "read the whole base with --format text: the findings under each part. json and edn bring the same as data (:findings, each with its :part, :code and :severity; :parts counts them; :unchecked what the installation could not judge), with the text under :report"
            "its findings about rules are those of `kimun eval '(validate-shapes)'` (which exits 0 with :conforms false: eval exits by whether the form ran, and plugins, guards and check read the value)"
            "stop receiving a rule as broken: deprecate it, `kimun declare add --to kimun/FILE.clj --by YOU --context NAME --require vocab.owl '(owl/deprecated prop:ID true)'`, ID being the id of the statement (rdf/type RULE sh/NodeShape) or its start: `kimun declare about RULE` shows it. In eval: (not-in-force) · (validate-shapes {:as-of \"DATE\"})"
            "not yet: --context chooses the shapes, not the facts. A rule of context C is judged with the facts of every context together, so what another context says can break it; checking a rule against the facts of one context only, or against what the project said at a past publication, does not exist"]}
   {:group "doctor"
    :about "the installation, in any directory: whether kimun is complete and whether a project is here. It does not read what the project says: `kimun check`"
    :lines ["  doctor                      one row per component, present | missing | broken | absent | unchecked, with what repairs it:"
            "                              kimun (its version and what runs it) · pod (the tree-sitter pod it reads code with) · python (the Python of the rule engine and its packages)"
            "                              database (the local one of this directory: can it be read and written, its schema version, what is left of older ones) · resident · project (are there declarations here, and a git repository)"
            "                              exit 7 (doctor/incomplete) when a component is missing; exit 5 (doctor/store) when the local database cannot be written; exit 0 otherwise, also with no project here. Never 3: the installation rejects nothing the project says"]
    :example "kimun doctor"
    :notes ["read it with --format text: the rows and one line that says whether the installation is complete and whether a project is here. json and edn bring the same as data (:components, :project, :verdict), with the text under :report"
            "it takes no options of its own: --strict, --full and --only are of `kimun check`, where the findings of the knowledge base are"
            "more about one component: `kimun pod path` · `kimun resident status` · `kimun --version`"]}
   {:group "related"
    :about "what a term is joined to"
    :lines ["  related A                   what A is joined to; symbols resolve to graph terms (exact name, else declared title/label; ambiguous exit 2, missing exit 1 with suggestions)"]
    :no-example "it needs a term of your project (`kimun declare terms` lists them): `kimun related NAME`"}
   {:group "rel"
    :about "how two terms are related"
    :lines ["  rel A B                     how A and B are related"]
    :no-example "it needs two terms of your project (`kimun declare terms` lists them): `kimun rel A B`"}
   {:group "common"
    :about "what two terms have in common"
    :lines ["  common A B                  what A and B have in common"]
    :no-example "it needs two terms of your project (`kimun declare terms` lists them): `kimun common A B`"}
   {:group "next"
    :about "the state of a term in its state machine (SCXML) and the events it accepts"
    :lines ["  next A [--advance [--event E]]   A's state in its SCXML machine and the events it accepts; --advance takes the transition (revertible with history revert)"]
    :no-example "it needs a term of your project that a state machine governs: `kimun next NAME`"}
   {:group "graph"
    :about "the propositions as a graph of nodes and links: neighbours, paths, cycles, order, components"
    :lines ["  graph data [--relation R] [--kind K] [--limit N]   the propositions as a node/link graph (the same `/api/graph` serves)"
            "  graph cycles [--relation R] [--limit N]   the cycles of the relations"
            "  graph node ID               one node with what leaves and reaches it"
            "  graph edges-from NODE       the propositions whose subject is NODE"
            "  graph edges-to NODE         the propositions whose object is NODE"
            "  graph neighbors NODE [--relation R]   the nodes joined to NODE"
            "  graph descendants NODE --relation R   the transitive closure of a relation from NODE"
            "  graph parent NODE --relation R   the nodes that reach NODE in one step over R"
            "  graph roots --relation R    the tops of R (nodes that reach another one and that nobody reaches)"
            "  graph find TEXT [--kind K] [--limit N]   the nodes whose ID or label holds TEXT, case insensitive, best match first"
            "  graph path FROM TO [--relation R] [--directed]   shortest path"
            "  graph order [--relation R]  dependency layers"
            "  graph components [--relation R]   components and isolated nodes"
            "  graph similar ID [--relation R] [--limit N]   nodes sharing targets"
            "  graph export [-o FILE] [--relation R]   the whole graph as the portable node-link map (nodes/links: what a graph UI consumes), or write it under the project root"
            "  graph export --rdf trig|turtle [--context C] [-o FILE]   the project as an RDF document instead (TriG keeps each context as a named graph; --context C, or C1,C2, keeps those contexts)"
            "             with --format text the answer is the document alone: `kimun graph export --rdf trig --format text > FILE` keeps it anywhere; -o FILE writes it under the project root and answers where, how many triples and how many parts the export lost"
            "             in the document `line=S,E` is RFC 5147 (positions from 0, E where the next line begins): line=6,7 is the line `declare about` calls :lines [7 7]"]
    :example "kimun graph data --limit 5"
    :notes ["a NODE is an id `graph data` or `graph find TEXT` shows; a relation is written as its context writes it (`context/relation`)"
            "the RDF export as data, with every part it loses: `kimun eval '(export-rdf {:format :trig})'` (:lost) · `kimun eval '(export-rdf-check)'`"]}
   {:group "search"
    :about "ranked search over the terms of the graph"
    :lines ["  search QUERY… [--k N] [--class C] [--ranker bm25|embedding|hybrid]   ranked search over the graph's terms: [{:id :title :score :tags :ranker}]; hybrid (BM25 + embeddings) by default when the optional adapter is active (bb embeddings-env), else bm25; --class keeps terms that are, descend from, or are instances of C"
            "  search --eval FILE [--k N] [--class C]   evaluate the search against a YAML question set: {n hit-at-1 hit-at-k mrr tag-hit-at-k}"]
    :example "kimun search readme"
    :notes ["it ranks terms, not file contents: for the text of the files, `kimun grep PATTERN`"]}
   {:group "grep"
    :about "search the text of the project files"
    :lines ["  grep PATTERN [--glob G]... [--literal] [--ignore-case] [--context N] [--limit N]   search project file contents (regex unless --literal; git-ignored and binary files skipped; read-only)"]
    :example "kimun grep kimun --limit 5"}
   {:group "models"
    :about "the document models, (def-projection …), the project declares: which documents each reads and whether they round-trip"
    :lines ["  models list [--counts] | show NAME | check [NAME]   the (def-projection …) models the project declares (--counts adds how many documents each links and reads), the rules of one, or whether the documents they link round-trip"
            "  models add-field NAME TERM --key K --placement frontmatter|title|section [--title T]   make a projection read a field its shape already declares"
            "  models remove-field NAME TERM   stop a projection from reading a field (its shape keeps the property), rolled back if no one would read a required one"]
    :example "kimun models list"}
   {:group "extract"
    :about "the typed payload of a document, read with a model"
    :lines ["  extract [MODEL] --input DOC.md [-o|--output FILE]   typed payload of a document (no store needed)"]
    :no-example "it needs a document and a model of your project (`kimun models list`): `kimun extract MODEL --input DOC.md`"}
   {:group "render"
    :about "the Markdown of a payload, written with a model"
    :lines ["  render [MODEL] --data PAYLOAD.json|yaml [-o|--output FILE]   Markdown of a payload"]
    :no-example "it needs a payload and a model of your project (`kimun models list`): `kimun render MODEL --data PAYLOAD.json`"}
   {:group "validate"
    :about "whether one document or payload fits its model"
    :lines ["  validate [MODEL] --input DOC.md | --data FILE [--mode render-validity|strict-roundtrip]"
            "                              MODEL (or --model): X.edn | def-projection NAME in kimun/"]
    :no-example "it needs a document and a model of your project (`kimun models list`): `kimun validate MODEL --input DOC.md`"
    :notes ["this is about one document and its model. The rules of the project (SHACL shapes): `kimun eval '(validate-shapes)'`, `kimun check NAME --context C` or `kimun check`"]}
   {:group "fields"
    :about "read or write one field of a document a model reads"
    :lines ["  fields get|show DOC PATH · fields set|create|update DOC PATH VALUE"
            "                              read or write one field of a linked projection document"]
    :no-example "it needs a document of your project that a model reads (`kimun models list --counts`): `kimun fields get DOC PATH`"}
   {:group "edit"
    :about "replace text in a project file, atomically and as an activity that can be reverted"
    :lines ["  edit FILE --edits EDN|-f FILE --expected-hash H [--actor A] [--reason R] [--group G]"
            "                              apply [{:old s :new s}] replacements to FILE atomically (hash-checked; an activity, revertable)"]
    :no-example "it writes, and needs the hash of the file as you read it: (:content-hash (decompose-doc \"FILE\")) in eval"}
   {:group "view"
    :about "a view of the graph written as a specIR spec"
    :lines ["  view export --view NAME|EDN --notation ID [--out FILE]   specIR spec YAML of a view (statechart, uml-class, component, activity); FILE stays under the project root"]
    :no-example "it needs a view of your project (in eval: (views)) or an EDN view spec: `kimun view export --view NAME --notation component`"}
   {:group "vocab"
    :about "compile an RDF vocabulary into a vocab.<P> context, and check the ones a repo compiled"
    :lines ["  vocab compile SOURCE --prefix P [--iri I] [--out F] | check [PREFIX]   compile a Turtle / RDF-XML vocabulary to a deterministic vocab.<P> context, or check sources and round trip"
            "             --author NAME --url URL --rdf-format turtle|xml   who the compiled vocabulary is attributed to, its source URL and its input format"]
    :no-example "it works on the vocabularies a repo compiles under resources/kimun/vocab/; elsewhere `vocab check` answers vocab/missing (exit 1)"
    :notes ["the vocabularies kimun bundles (rdf, rdfs, owl, sh, skos, …) are not checked from a project: `kimun pkg list` lists them"
            "the tests of the languages kimun can express (RDF, SKOS, SPARQL, SHACL, OWL RL, …) are another command: `kimun languages`"]}
   {:group "languages"
    :about "test the formal languages: a battery that says, for each language and level, whether the graph of kimun writes it, gives it back unchanged and runs it like its reference implementation"
    :lines ["  languages [LANGUAGE…]     run the battery and answer a table, one row per language and level: passed | failed | cantTell | inapplicable | untested, with what happened, whole, and what must exist first, in words"
            "                            LANGUAGE (any case; none: all ten): RDF SKOS SPARQL SHACL \"OWL RL\" SCXML Prolog ELIZA Lisp SHRDLU"]
    :example "kimun languages"
    :notes ["read it with --format text: what is measured, the table, and every check of the rows that ran. json and edn bring the same as data (:rows, each with its :checks) and the text in :report. In the data :why of a failed row is one line (what each check found is cut at 120 characters; :checks has it whole), :needs names nodes of the plan of kimun and :missing-first says each of them in words"
            "levels: 1 represents (the case is written as statements of the graph) · 2 conserves (it comes back to the language unchanged) · 3 runs alike (kimun's own engine answers what the reference implementation answers)"
            "it brings its own cases and reads nothing of the project; it needs the reference implementations (rdflib, owlrl, pyoxigraph: `kimun eval '(semantic-health)'`), and without them the rows that run say cantTell"
            "a failed row is an answer, not an error: the exit code is 0 whenever the battery ran. In this version RDF, SKOS, SHACL and OWL RL run levels 1 and 2 and SPARQL level 3; the other rows are untested and say why"
            "DELEGATED in a row: today kimun sends that language to its reference implementation and returns the answer ((sparql QUERY), (validate-shapes), (reason)); that is not running it and never counts as passed"
            "in eval: (language-battery) · (language-battery {:languages [\"SPARQL\"]})"]}
   {:group "types"
    :about "the universal types of the project and the structure of its files"
    :lines ["  types list | check [FILE…] | compact [PATH…] [--cluster] [--min-run N]  universal typing & AST compaction"]
    :example "kimun types list"}
   {:group "plugins"
    :about "the plugins (groups of commands) active in the project: the ones kimun brings and the ones kimun/plugins/*.clj declares"
    :lines ["  plugins [list | show NAME]    list or inspect active baseline and project-governed plugins (`kimun/plugins/*.clj`)"]
    :example "kimun plugins list"}
   {:group "pkg"
    :about "the packages (vocabularies and plugins by ring): validate, list, scaffold"
    :lines ["  pkg check [--ring N] | list [--ring N] | new --ring <1|2|3|4> <id> [--dir DIR] [--prefix P] [--iri I] [--quarantine --retire-when C] [--overwrite]   validate pkg.edn manifests, list in ring order, or scaffold per-ring package"
            "  pkg init <name> [--kind clj|ui] [--dir DIR] [--no-lean]   generate a complete governed plugin repository (packages/, kimun.lock.edn, formal/lean, CI, hook, AGENTS.md)"
            "             pkg init --kind clj|ui [--dir DIR] [--no-lean] [--lean] · pkg init --overwrite --quarantine --retire-when CRITERIA   refuse to overwrite, run the Lean proofs, mark generated, or set the retirement condition"]
    :example "kimun pkg list"}
   {:group "code"
    :about "Code Mode: a read-only Clojure expression over `sdk/*`, in an isolated process with limits"
    :lines ["  code catalog                list the read-only Clojure SDK (`sdk/*`) for Code Mode"
            "  code eval CODE              evaluate a read-only Clojure expression in an isolated SCI subprocess (`sdk/*`, 5000 ms timeout, 64 KiB cap; pass `--` before expressions starting with `-`)"]
    :example "kimun code catalog"
    :notes ["`sdk/*` is another, smaller catalog than the forms of eval (`kimun help forms`)"]}
   {:group "include"
    :about "what this repo versions in git, from kimun.include.edn"
    :lines ["  include check [--staged] · gitignore [--write] · hook --install|--uninstall"
            "                              what this repo versions in git, from kimun.include.edn"]
    :no-example "it needs a kimun.include.edn at the project root; without one `include check` answers include/missing (exit 1)"}
   {:group "pod"
    :about "the tree-sitter pod kimun reads code with: where it is looked up, and how to install it"
    :lines ["  pod install [--version V]   install the tree-sitter pod of release V (default: this kimun's) into ~/.kimun/pods/<version>/<platform>/, verified against SHA256SUMS and MANIFEST.edn; a project that vendors kimun runs this (or sets KIMUN_POD); --version is rewritten to --pod-version inside this group"
            "  pod path                    which pod the lookup resolves ($KIMUN_POD → user cache → checkout dev build → bundle lib/) and why"]
    :example "kimun pod path"}
   {:group "pdf"
    :about "the text of a PDF, as blocks or as a derived Markdown document"
    :lines ["  pdf blocks FILE             extract a PDF's text blocks (page, bbox, kind, text); writes nothing"
            "  pdf ingest FILE [--dir DIR] write <name>.pdf.md (derived projection of FILE) next to FILE or under DIR, through the activity funnel; the PDF stays the authority"]
    :no-example "it needs a PDF of yours: `kimun pdf blocks FILE.pdf`"}
   {:group "serve"
    :about "the HTTP API over the commands"
    :lines ["  serve [start] [--port N] [--host H] [--token T] [--cors] [--max-body BYTES]   HTTP API over the commands (default 127.0.0.1:8787; a non-loopback --host or --cors needs a token; routes are confined to the project)"
            "                              --token (or $KIMUN_SERVE_TOKEN) requires `Authorization: Bearer TOKEN`"]
    :no-example "it runs until it is stopped: `kimun serve --port 8787`"}
   {:group "mcp"
    :about "the MCP server over stdio: the commands as tools"
    :lines ["  mcp [--extension CMD]…      MCP server over stdio (JSON-RPC, one message per line): declare, stores, code, eval, plugins, types, models, graph and sexpr commands as tools; each --extension CMD is an MCP server over stdio whose tools are mounted too (docs/v2/06, section mcp)"]
    :no-example "it runs until its input ends: `kimun mcp`"}
   {:group "repl"
    :about "an interactive session of eval on stdin/stdout"
    :lines ["  repl [start] [--memory|--engine ENGINE]   stateful interactive Clojure S-expression REPL on stdin/stdout"]
    :no-example "it runs until its input ends: `kimun repl`; the forms are those of `kimun help forms`"}
   {:group "resident"
    :about "the service kimun leaves running per project so the next command answers fast"
    :lines ["  resident [status|stop|start]  inspect, stop, or start the per-project resident session server"
            "             --root PATH --socket FILE --lock FILE --idle-ms MS   where the project root and the resident socket, lock and idle timeout are"]
    :example "kimun resident status"}
   {:group "anchors" :retired true
    :about "retired: use `kimun declare anchors`"
    :lines ["  anchors                     retired: answers cli/usage naming `declare anchors`"]}
   {:group "anchor" :retired true
    :about "retired: use `kimun declare add`"
    :lines ["  anchor add                  retired: answers cli/usage naming `declare add`"]}
   {:group "derive" :retired true
    :about "retired: use `kimun declare generate`"
    :lines ["  derive                      retired: answers cli/usage naming its replacement (generated)"]}])

(def ^:private group-rows
  "The names of the groups as the first screen lists them."
  (let [named (remove #(= "start" (:group %)) topics)
        live (map :group (remove :retired named))
        row (fn [names] (str "  " (str/join " " names)))]
    (concat (map row (partition-all 13 live))
            [(str "  retired, each names its replacement: " (str/join " " (map :group (filter :retired named))))])))

(def usage
  "The first screen: what `kimun`, `kimun help` and `kimun --help` show."
  (str/join
   "\n"
   (concat
    ["kimun — what a project says, where it says it and since when (content-addressed knowledge store, SLDB v2)"
     ""
     "usage: kimun <group> <command> [options]"
     "       kimun eval '<form>'        evaluate a form; a bare '(...)' is eval too"
     "       kimun help <group>         the commands of one group, its options and an example that runs"
     "       kimun help forms [WORD]    the forms of eval, one per line; WORD keeps one category or the forms that mention it"
     "       kimun help all             every command of every group on one page"
     "       options anywhere: --format json|edn|text (json unless asked; text is the one to read) · --help · --version · to keep an answer: > FILE (-o FILE is only for extract, render and graph export)"
     ""
     "by what you want to do (what is between `` runs as written; CAPITALS are yours to replace):"
     "  start in a project            `kimun help start`   there is no init: a project is its kimun/*.clj files"
     "  check the installation        `kimun doctor`   in any directory: is kimun complete (its version, the pod it reads code with, the Python of the rule engine, the local database, the resident) and is a project here. It does not read what the project says; exit 7 when a component is missing, 5 when the database cannot be written"
     "  check the knowledge base      `kimun check`   what the project says, in three parts: structure (can it be read), backing (does each source still say it) and rules (does it hold). It does not look at the installation; exit 3 on an error"
     "  what a file says              `kimun declare about --path README.md`   each statement read from the file and its context, and each part of the file that backs one: its lines, its text and since which publication"
     "                                `kimun declare anchors`   every anchored part and whether it still resolves · in eval: (backing {:path \"README.md\"}) · (anchors {:path \"README.md\"})"
     "  what is said about a name     `kimun declare about NAME`   names: `kimun declare terms` · by relation and context: `kimun eval '(q {:r \"REL\" :context \"C\"})'`"
     "  what it said before           `kimun publications`   a publication (ES: publicación) is what kimun saw each time the sources changed"
     "                                `kimun publications show PUB --context C`   what it said then · `kimun publications diff FROM TO`   what changed and the files that caused it"
     "  whether anything changed      `kimun stores changed --since HEAD`   the files that differ from that commit · `kimun history list`   what kimun itself wrote"
     "  why a statement holds         `kimun declare about --proposition ID`   in one answer, under :backing: each source that backs it with its file, part, lines, text and the publication since which it says so (ID: the id an answer shows, whole or shortened)"
     "                                `kimun eval '(certainty \"prop:ID\")'`   how it stands; one no longer said answers :not-said, since when it was said and the publication where it stopped (:never-said: no publication said it); ID whole or shortened here too, as in every form that takes prop:ID"
     "  index a statement             `kimun declare about --proposition ID`   its properties too: the ones it brings by how it was said (context of origin, source and part, reader, language of the source, the publication since which it is said) apart from the ones written about it, each with who wrote it · what is said about a context: `kimun declare about C`"
     "                                `kimun declare sharing context=C source=README.md`   the statements that share a set of properties (a context is the properties a series of statements share) · write one: `kimun declare add --to kimun/FILE.clj --by YOU '(dcterms/subject prop:ID TOPIC)'` (ID whole or its start); of what it speaks, through which channel it arrived, until when it holds, each with its relation: `kimun help declare`"
     "  if a source went silent       `kimun declare without --path README.md`   if that file stopped saying it: each fact it backs, left without backing or still backed and by which other source (--proposition ID keeps one fact)"
     "                                a count over the backings kimun knows: it writes nothing, runs no rule, does not say what is true and tries no new statement (kimun has no command for that: see the end of this screen)"
     "  check the rules               `kimun eval '(validate-shapes)'`   every rule (SHACL shape) against the facts of all contexts together, except the ones not in force; exits 0 either way, the verdict is :conforms"
     "                                `kimun check NAME --context C`   one term under the rules of C, same facts; exit 3 when a fact breaks one · `kimun check`   every rule and the rest of the base, exit 3 on an error · a rule or a fact that is deprecated, expired or replaced stops counting and the answer says which and why: `kimun declare add --to kimun/FILE.clj --by YOU '(owl/deprecated prop:ID true)'` · as it was on a date: `kimun check --as-of 2026-06-01` (`kimun help check`)"
     "  export to a standard format   `kimun graph export --rdf trig --context C --format text`   the RDF document alone (trig or turtle): add > FILE to keep it in a file"
     "                                `kimun eval '(export-rdf {:format :trig :contexts [\"C\"]})'`   the same as data, with what the export loses (:lost) · `kimun eval '(export-rdf-check)'`"
     "  query in a standard language  `kimun sparql 'SELECT ?g ?a ?r ?b WHERE { GRAPH ?g { ?a ?r ?b } } LIMIT 5'`   SPARQL; GRAPH ?g or --context C keeps the contexts apart"
     "  test the formal languages     `kimun languages`   the battery of tests of RDF, SKOS, SPARQL, SHACL, OWL RL and five more: per language and level, passed, failed or untested, and what is missing"
     "  find                          `kimun search WORDS`   terms · `kimun grep PATTERN`   text of the files · `kimun graph find TEXT`   nodes"
     "  write                         `kimun declare add --to kimun/FILE.clj 'FORM'` · `kimun declare remove --to kimun/FILE.clj 'FORM'` · undo: `kimun history revert ID`"
     ""
     "not yet — no command and no form does these, so do not look for one:"
     "  try a statement without writing it, inside a context (declare add writes; eval --memory puts it in the context kimun.session)"
     "  check a rule against the facts of one context only, or as the facts were at a past publication"
     ""
     "groups — `kimun help GROUP`:"]
    group-rows
    [""
     exit-codes])))

(defn- entries
  "The commands in `lines`, each with its continuation lines: `{:signature :lines}`."
  [lines]
  (reduce (fn [out line]
            (cond
              (re-matches #"  [a-z].*" line)
              (conj out {:signature (second (re-find #"^  \S+(.*?)(?:\s{3,}|$)" line)) :lines [line]})
              (seq out)
              (update-in out [(dec (count out)) :lines] conj line)
              :else out))
          []
          lines))

(defn- options-of
  "The options `lines` name, each with what its spec says: `  --name REF   description`."
  [lines]
  (let [text (str/join "\n" lines)
        named? (fn [k] (re-find (re-pattern (str "(?<![\\w-])--" (java.util.regex.Pattern/quote (name k)) "(?![\\w-])")) text))
        rows (for [[k spec] (sort-by key specs/group-specs)
                   :when (named? k)]
               [(str "--" (name k) (when-let [r (:ref spec)] (str " " r))) (:desc spec)])
        width (apply max 0 (map (comp count first) rows))]
    (for [[flag desc] rows]
      (str "  " flag (apply str (repeat (- (+ 3 width) (count flag)) " ")) desc))))

(defn- of-group
  "The help of the group of `topic`: what it is for, its commands, its options, an example
   that runs (or why it has none) and its notes."
  [{:keys [group about lines example no-example notes retired]}]
  (let [options (options-of lines)]
    (str/join
     "\n"
     (concat
      [(str "kimun " group " — " about) ""]
      (when-not retired ["commands:"])
      lines
      (when (seq options) (concat ["" "options (the ones of every command: `kimun help all`):"] options))
      (when example ["" "an example that runs as written in a project (add --format text to read it):" (str "example: " example)])
      (when no-example ["" (str "no example that runs anywhere: " no-example)])
      (when (seq notes) (cons "" (map #(str "· " %) notes)))))))

(defn- of-subcommand
  "The lines of `topic` about subcommand `sub`, when one of its commands names it."
  [{:keys [lines]} sub]
  (let [word (re-pattern (str "(?<![\\w-])" (java.util.regex.Pattern/quote sub) "(?![\\w-])"))]
    (when-let [named (seq (filter #(re-find word (:signature %)) (entries lines)))]
      (str/join "\n" (cons "usage: kimun …" (mapcat :lines named))))))

(def reference
  "Every command of every group on one page: what `kimun help all` shows."
  (str/join
   "\n"
   (concat
    ["kimun — every command; `kimun help GROUP` adds the options, an example and what the group does not do yet"
     ""
     "usage: kimun <group> <command> [options]"
     "       kimun '<s-expr>' | eval '<s-expr>' | repl"
     "       kimun --version | --help"]
    (mapcat (fn [{:keys [group about lines]}] (concat ["" (str group " — " about)] lines)) topics)
    [""]
    global-options
    ["" exit-codes])))

(def forms-topic
  "The topic of `kimun help forms [WORD]`: the forms of eval. Only a process that holds the
   SDK can list them, so the client forwards it."
  "forms")

(def group-names
  "The names of the command groups the help knows, retired ones too."
  (into #{} (comp (map :group) (remove #{"start"})) topics))

(defn output-refusal
  "`{:message :data}` of the usage error of a command line (positionals `args`, options
   `opts`) that gives `-o FILE` to a command of kimun that writes no file (`output-takers`
   are the ones that do), else nil: it printed its answer and left no file, without a
   word. A group kimun does not know is a plugin of the project, which reads its own
   options."
  [args opts]
  (let [[group sub] args
        eval? (and (string? group) (str/starts-with? (str/triml group) "("))]
    (when (and (contains? opts :output)
               (not (:help opts))
               (not= "help" group)
               (or eval? (contains? group-names group))
               (not (some #(= % (vec (take (count %) args))) output-takers)))
      {:message (str "`" (if eval? "eval" (str/join " " (remove nil? [group (when (= "graph" group) sub)])))
                     "` writes no file: -o FILE is only for `extract`, `render` and `graph export`. "
                     "Nothing was written to " (:output opts) "; redirect the answer instead: kimun "
                     (if eval? "'(…)'" (str group " …")) " > " (:output opts))
       :data {:option :output :file (:output opts) :takers (vec (sort (map #(str/join " " %) output-takers)))}})))

(defn help
  "What a command line asking for help is answered, given its positionals: the help of its
   group (`help GROUP` alike), narrowed to the lines of a subcommand when it names one; every
   command for `help all`; else the first screen."
  [args]
  (let [[group sub] (if (= "help" (first args)) (rest args) args)
        topic (first (filter #(= group (:group %)) topics))]
    (cond
      (and (= "all" group) (= "help" (first args))) reference
      topic (or (when sub (of-subcommand topic sub)) (of-group topic))
      :else usage)))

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
