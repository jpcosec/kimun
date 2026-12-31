(ns kimun.surface.specs
  "Merged babashka.cli option specifications for all `kimun` CLI command groups.
   Kept pure data with no command namespace requires so `kimun.command.core`
   parses options without loading command implementations, and the client finds the
   group of a command line without them.")

(def group-specs
  "Union of option specs for all CLI command groups, matching each group's
   `spec` var plus resident lifecycle options."
  {:about       {:ref "NAME" :desc "publications show/diff: only the statements naming this term, relation or file"}
   :actor       {:ref "A" :desc "history list/revert: filter by activity actor / actor of the revert"}
   :author      {:ref "NAME" :desc "Vocabulary author recorded as :by metadata"}
   :beats       {:ref "N" :desc "Stop after N observations (stores heartbeat; default: until interrupted)"}
   :by          {:ref "NAME" :desc "declare add: the author the form is signed with (default: $KIMUN_AUTHOR, else git config user.name, else kimun-<entry>)"}
   :check       {:desc "declare generate: do not write; say which generated files differ from what their recipe gives today (exit 3 if any)" :coerce :boolean}
   :cluster     {:desc "Group inferred AST structures across files (`types compact`)" :coerce :boolean}
   :context     {:ref "NAME" :desc "declare add: create the file given by --to with (ns NAME) when it does not exist; check: the context whose shapes judge the facts; publications show/diff: only the statements of this context"}
   :cors        {:desc "Send CORS headers and answer the OPTIONS preflight (needs a token)" :coerce :boolean}
   :data        {:alias :d :ref "FILE" :desc "Payload file (.json, .yaml, .yml) to render or validate"}
   :declared-only {:desc "declare read: do not run the readers of (reading …); only what the declarations say" :coerce :boolean}
   :dir         {:ref "DIR" :desc "Target directory (pkg new / pkg init)"}
   :directed    {:desc "Follow the graph directed (graph path)" :coerce :boolean}
   :engine      {:ref "KIND" :desc "Where the session is kept: `memory`, `database` or `auto` (the database)"}
   :entry       {:ref "NAME" :desc "declare add: the entry writing (cli, mcp…); names the last-resort author kimun-NAME (default cli)"}
   :exact       {:desc "declare about: only the term itself, not the more specific ones (UI.view.dashboard under UI.view)" :coerce :boolean}
   :edits       {:ref "EDN" :desc "edit: EDN list of {:old s :new s :replace-all? bool} maps"}
   :expected-hash {:ref "H" :desc "edit: required sha256 of the file as read (:content-hash of decompose-doc)"}
   :file        {:alias :f :ref "FILE" :desc "Read input/query from FILE (`eval`, `sparql`)"}
   :full        {:desc "Inspect every node/anchor without scope filtering (stores sense, health, heartbeat); check: one finding per case" :coerce :boolean}
   :glob        {:ref "GLOB" :desc "grep: only search files matching this glob (repeatable; kimun glob syntax)" :coerce [:string]}
   :ignore-case {:desc "grep: match case-insensitively" :coerce :boolean}
   :literal     {:desc "grep: treat PATTERN as a fixed string, not a regex" :coerce :boolean}
   :group       {:ref "G" :desc "history: activities grouped under G (list filter / revert target)"}
   :host        {:ref "HOST" :desc "Address to bind (default 127.0.0.1; a non-loopback host needs a token)"}
   :idle-ms     {:ref "MS" :desc "Resident idle shutdown timeout in milliseconds (resident start)"}
   :input       {:alias :i :ref "FILE" :desc "Markdown file to extract or validate"}
   :install     {:desc "Install the pre-commit hook" :coerce :boolean}
   :interval    {:ref "SECONDS" :desc "Seconds between observations (stores heartbeat; default 30, minimum 0.1)"}
   :iri         {:ref "IRI" :desc "Namespace IRI of the vocabulary (vocab compile)"}
   :extension   {:ref "CMD" :desc "mcp: start CMD (an MCP server over stdio) and mount its tools; repeatable" :coerce [:string]}
   :key         {:ref "K" :desc "The key a projection field is read from (models add-field)"}
   :k           {:ref "N" :desc "Maximum hits (`search`: ranked graph terms; default 10)"}
   :as-of       {:ref "DATE" :desc "check, declare about, declare sharing: as it was on DATE, 2026-06-01 (the whole day, UTC) or an instant 2026-06-01T12:00:00Z: which statements were in force then (default: today)"}
   :standing   {:desc "declare about: only what stands — no statement another one :replaces and none not in force; :not-in-force in the answer says how many were left out, each with why and what replaces it" :coerce :boolean}
   :advance     {:desc "next: take the transition (through the activity log, revertible)" :coerce :boolean}
   :event       {:ref "E" :desc "next --advance: the event to take when the state accepts several"}
   :ranker      {:ref "R" :desc "search: bm25 | embedding (default: embedding when the optional adapter is active, else bm25)"}
   :eval        {:ref "FILE" :desc "search: evaluate the search against a YAML question set (questions: [{id, question, expected_atom_ids, expected_tags}]) -> hit@1, hit@k, MRR"}
   :class       {:ref "CLASS" :desc "Keep only terms that are or descend from CLASS (`search`)"}
   :counts      {:desc "Include how many documents each model links and reads (models list; reads them all)" :coerce :boolean}
   :kind        {:ref "KIND" :desc "Plugin repo template kind: clj (default) or ui (pkg init)"}
   :lean        {:desc "Execute Lean 4 builds (`lake build`) required by :governance" :coerce :boolean}
   :limit       {:ref "N" :desc "Maximum number of results (`sparql`, `graph data`) or paths (`graph cycles`)"}
   :lock        {:ref "PATH" :desc "Lock file path for resident single-instance guard"}
   :memory      {:desc "Keep the db in memory only; by default it is also stored in the project's database" :coerce :boolean}
   :min-run     {:ref "N" :desc "Minimum consecutive block run length collapsed by `types compact` (default 3)"}
   :mode        {:ref "MODE" :desc "validate: render-validity (default) | strict-roundtrip"}
   :model       {:alias :m :ref "MODEL" :desc "Path to MODEL.edn or declared def-projection name"}
   :no-lean     {:desc "Omit formal/lean proof module from pkg init scaffold" :coerce :boolean}
   :no-reading  {:desc "Skip `(reading ...)` project scan when opening the session" :coerce :boolean}
   :notation    {:ref "ID" :desc "Notation id to draw the view with (`view export`)"}
   :once        {:desc "Make single observation explicit (stores sense; no daemon)" :coerce :boolean}
   :only        {:ref "SEVERITY" :desc "check: only the findings of one severity: expected, repairable, or error"}
   :out         {:ref "FILE" :desc "File under the project root to write (`view export`)"}
   :output      {:alias :o :ref "FILE" :desc "extract, render, graph export: write the result to FILE (`-` = envelope only); any other command refuses it"}
   :overwrite   {:desc "Overwrite existing generated files (pkg new / pkg init)" :coerce :boolean}
   :part        {:ref "EDN" :desc "declare without: only one part of the file, written as an answer shows it under :part, e.g. '[[\"Title\" \"Section\"] {:type :paragraph, :n 1}]'"}
   :path        {:ref "PATH" :desc "declare about: project file path relative to working directory; declare without: the file that goes silent, relative to the project root"}
   :placement   {:ref "P" :desc "Where a projection field is read from: frontmatter, title or section (models add-field)"}
   :pod-version {:ref "V" :desc "Release version to install the tree-sitter pod from (pod install --version V; default: this kimun's version)"}
   :port        {:ref "N" :desc "TCP port (default 8787; 0 picks a free one)"}
   :max-body    {:ref "BYTES" :desc "Max request body in bytes (default 2 MiB; SERVE-4)"}
   :prefix      {:ref "PREFIX" :desc "Prefix name for vocab.<prefix> (vocab compile)"}
   :proposition {:ref "ID" :desc "declare about: inspect a proposition by its ID (whole, or its first 6 characters or more) and the propositions referencing it; declare without: only that one"}
   :quarantine  {:desc "Mark generated Ring 4 package with :quarantine? true" :coerce :boolean}
   :reason      {:ref "R" :desc "history revert: reason recorded on the revert activity"}
   :rdf         {:ref "SYNTAX" :desc "graph export: the project as an RDF document, trig or turtle, instead of the node-link map (--context C keeps those contexts)"}
   :rdf-format  {:ref "RDF" :desc "Input RDF format override: turtle | xml"}
   :read-only   {:desc "Reject expressions that mutate the DB (`eval --read-only`)" :coerce :boolean}
   :require     {:ref "NS" :desc "declare add: a context the new file requires, vocab.X under the alias X (with --context; repeatable)" :coerce [:string]}
   :retire-when {:ref "CRITERIA" :desc "Required retirement condition when --quarantine is set"}
   :relation    {:ref "R" :desc "Only this relation, as its context writes it (graph data, graph cycles)"}
   :ring        {:ref "N" :desc "Filter packages or target ring (1-4)"}
   :root        {:ref "PATH" :desc "Project root directory (resident start)"}
   :set         {:ref "COMMIT" :desc "Commit to record in seen.edn (stores seen)" :coerce [:string]}
   :since       {:ref "COMMIT" :desc "Commit to compare the working tree with (stores changed; default: pointer)"}
   :socket      {:ref "PATH" :desc "Unix socket path for resident server"}
   :staged      {:desc "Check the staged set instead of the whole index (pre-commit)" :coerce :boolean}
   :stdin       {:desc "Read S-expression code from stdin (`eval --stdin`)" :coerce :boolean}
   :strict      {:desc "check: exit with 3 also when there are repairable findings" :coerce :boolean}
   :to          {:ref "FILE" :desc "declare add/remove: declaration file under the project to append to or remove a form from"}
   :token       {:ref "TOKEN" :desc "Require `Authorization: Bearer TOKEN` (else $KIMUN_SERVE_TOKEN; none = loopback only; empty is an error)"}
   :tolerant    {:desc "Isolate broken declaration files and missing includes instead of aborting" :coerce :boolean}
   :uninstall   {:desc "Remove the pre-commit hook" :coerce :boolean}
   :url         {:ref "URL" :desc "Canonical source URL recorded in :origin"}
   :title       {:ref "T" :desc "The title of the section a projection field is read from (models add-field)"}
   :view        {:ref "NAME|EDN" :desc "A declared view name or an EDN view spec (`view export`)"}
   :write       {:desc "Write the managed block into .gitignore (default: print it)" :coerce :boolean}})
