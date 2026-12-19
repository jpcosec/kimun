(ns kimun.ports.contracts
  "Ring 0 service port contracts: pure `defprotocol` interfaces separating
   stable architectural boundaries from interchangeable Clojure, Rust pod, or
   Python adapter implementations (`docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md` §3.2).")

(defprotocol ParserPort
  "Contract for syntactic source parsers (e.g. tree-sitter pod)."
  (parser-available? [this]
    "True when the underlying parser backend is reachable.")
  (parser-version [this]
    "Version map or string of the active parser backend, or nil.")
  (parse-source [this lang text]
    "Parses `text` under grammar keyword/string `lang` into a CST map.")
  (query-source [this lang text query-str]
    "Runs structural query `query-str` over `text` in `lang`, returning captures."))

(defprotocol WorkspaceIO
  "Contract for confined workspace file reading, searching, editing, and revertible writes."
  (io-read-file [this rel-path]
    "Reads project-relative `rel-path` returning `{:path :content :content-hash}` or nil.")
  (io-list-files [this opts]
    "Lists project-relative files honoring gitignore and confinement.")
  (io-grep [this pattern opts]
    "Searches project files for `pattern` returning `{:matches :files-searched :truncated}`.")
  (io-apply-edits! [this rel-path edits opts]
    "Applies guarded edits to `rel-path` honoring `:expected-hash` and provenance.")
  (io-merge3 [this base ours theirs]
    "Three-way merges text versions returning `{:text :conflict? :conflicts}`.")
  (io-record-write! [this writes opts]
    "Atomically writes/deletes files recording a revertible activity.")
  (io-revert! [this selector opts]
    "Reverts one or more recorded write activities LIFO."))

(defprotocol LanguageReader
  "Contract for language-specific source extraction into Kimun `doc` maps and anchor parts."
  (reader-id [this]
    "Keyword identifying this language reader (e.g. `:markdown`, `:clojure`).")
  (reader-accepts? [this path]
    "True when this reader handles files at `path`.")
  (reader-doc [this path text]
    "Extracts plain `doc` data (`:front`, `:sections`, `:tables`, `:code`, `:text`) from `text`.")
  (reader-parts [this host text]
    "Returns addressable anchor parts for `text`, or nil when unavailable."))

(defprotocol CapabilityProvider
  "Contract for bricks that publish typed operations to MCP, Code Mode, and docs."
  (provider-capabilities [this]
    "Returns vector of capability descriptor maps `{:name :doc :read-only? :effect :input-schema :output-schema}`.")
  (invoke-capability [this cap-name args ctx]
    "Invokes capability `cap-name` with validated `args` under `ctx`."))
