(ns kimun.project-session.interface
  "Opens the session of a project and keeps it current."
  (:require [kimun.project-session.core :as impl]))

(defn apply-incremental-files!
  "The one incremental sync of project files into a live `session`: retracts the `:observed` propositions of `retract-set`, re-reads `changed-vec` with the cached compiled readers in `readers-cache` (small batches) or the declared ones, and, when the project declares `def-projection`s, re-ingests the linked documents and replaces the projection propositions."
  [& args]
  (apply impl/apply-incremental-files! args))

(def base-plugins
  "Declarative descriptors for Kimun's baseline CLI groups and core kernel plugins."
  impl/base-plugins)

(defn declaration-or-lock-path?
  "True when relative path `rel` is a governed `.clj` declaration, `kimun.edn`, or `kimun.lock.edn` whose change requires reloading project declarations."
  [& args]
  (apply impl/declaration-or-lock-path? args))

(defn has-project-sources?
  "True when `root` has local `kimun/**/*.clj` files or `.clj` entries pinned via `kimun.lock.edn`."
  [& args]
  (apply impl/has-project-sources? args))

(defn open-project-session
  "Opens a live `kimun.lib.session.session` loaded with `base-plugins`, all governed declarations and plugins under `<root>/kimun/`, `(reading ...)` facts (unless `:no-reading` option is set), and the SDK functions `:sdk` builds (`kimun.sdk.interface/compose`; none without it)."
  [& args]
  (apply impl/open-project-session args))

(def project-dir
  "Convention directory holding governed declarations and plugins (`kimun/`)."
  impl/project-dir)

(defn project-files
  "Sorted `*.clj` relative paths under `<root>/kimun/` (`[]` when absent)."
  [& args]
  (apply impl/project-files args))

(defn project-propositions
  "Evaluates `<root>/kimun/**/*.clj` declarations and (unless `:declared-only`) runs `(reading ...)` readers over project files, returning `{:root :files :results :propositions :reading-errors}`."
  [& args]
  (apply impl/project-propositions args))

(defn project-reader
  "Returns `(fn [relative-path] text-or-nil)` safely scoped under `root`."
  [& args]
  (apply impl/project-reader args))

(defn project-root
  "Resolves project root from `cwd`: nearest ancestor containing `kimun/`, else the enclosing git repository root, else canonicalized `cwd`."
  [& args]
  (apply impl/project-root args))

(defn project-sources
  "Reads `{:file rel :text ...}` entries for all `.clj` entries pinned via `kimun.lock.edn` (deduplicated against local files) and all `*.clj` under `<root>/kimun/`."
  [& args]
  (apply impl/project-sources args))

(defn projection-post-db-fn
  "Returns a `:post-db-fn` callback for `session/open` and `session/reload!` that ingests linked projection documents when `def-projection` specs exist, reusing git-blob cache when available."
  [& args]
  (apply impl/projection-post-db-fn args))

(defn reading-assert-ops
  "Computes `:assert` transaction ops emitted by `(reading ...)` readers under `root`."
  [& args]
  (apply impl/reading-assert-ops args))

(defn repo-files
  "Lists candidate project files using git tracked+untracked files when inside a repository, otherwise walking the directory tree."
  [& args]
  (apply impl/repo-files args))

(defn session-backend
  "Returns keyword `:datalevin`, `:memory`, or active engine kind describing the session DB."
  [& args]
  (apply impl/session-backend args))

(defn with-project-session
  "Opens a project session via `open-project-session`, invokes `(f info)`, and guarantees `session/close!` in `finally`."
  [& args]
  (apply impl/with-project-session args))
