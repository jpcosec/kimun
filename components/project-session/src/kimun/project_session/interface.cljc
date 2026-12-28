(ns kimun.project-session.interface
  "Opens the session of a project and keeps it current."
  (:require [kimun.project-session.core :as impl]))

(defn apply-incremental-files!
  "The one incremental sync of project files into a live `session`: retracts the `:observed` propositions of `retract-set`, re-reads `changed-vec` with the cached compiled readers in `readers-cache` (small batches) or the declared ones, and, when the project declares `def-projection`s, re-ingests the linked documents and replaces the projection propositions."
  [& args]
  (apply impl/apply-incremental-files! args))

(defn has-project-sources?
  "True when `root` has local `kimun/**/*.clj` files or `.clj` entries pinned via `kimun.lock.edn`."
  [& args]
  (apply impl/has-project-sources? args))

(defn open-project-session
  "Opens a live `kimun.session.session` loaded with `base-plugins`, all governed declarations and plugins under `<root>/kimun/`, `(reading ...)` facts (unless `:no-reading` option is set), and the SDK functions `:sdk` builds (`kimun.sdk.interface/compose`; none without it)."
  [& args]
  (apply impl/open-project-session args))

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

(defn repo-files
  "Lists candidate project files using git tracked+untracked files when inside a repository, otherwise walking the directory tree."
  [& args]
  (apply impl/repo-files args))

(defn warnings
  "The warnings of the open session `info`, with what its engine could not store up to now."
  [info]
  (impl/warnings info))

(defn database-dir
  "Where the database of the project at `root` is kept."
  [root]
  (impl/database-dir root))

(defn branch
  "The name of the database of `root`: its git branch, `main` without one."
  [root]
  (impl/branch root))

(defn session-backend
  "Returns keyword `:database`, `:memory`, or active engine kind describing the session DB."
  [& args]
  (apply impl/session-backend args))

(defn with-project-session
  "Opens a project session via `open-project-session`, invokes `(f info)`, and guarantees `session/close!` in `finally`."
  [& args]
  (apply impl/with-project-session args))

(defn with-lender
  "Runs `(body)` with `lender`, `(fn [root opts f])`, answering `with-read-session`."
  [lender body]
  (impl/with-lender lender body))

(defn with-read-session
  "Runs `(f info)` over a read-only in-memory session of the project at `cwd` (`opts`: `:sdk`, `:tolerant?`, `:quiet?`), the one the lender keeps when there is one."
  [cwd opts f]
  (impl/with-read-session cwd opts f))

(defn statement-history
  "Since when the project at `cwd` says each proposition of `ids`, read from the database
   it already has without writing in it: `{id history}`, nil without a readable database."
  [cwd ids]
  (impl/statement-history cwd ids))

(defn propositions-at
  "The propositions the project at `cwd` held at the publication `name` means, read from
   the database it already has: `{:publication p :propositions [..]}`, nil without a readable database."
  [cwd name]
  (impl/propositions-at cwd name))

(defn statement-ids
  "The ids of the statements some publication of the project at `cwd` said that start with
   `prefix`, those no longer said too; nil without a readable database."
  [cwd prefix]
  (impl/statement-ids cwd prefix))

(defn eval-ro
  "Evaluates `forms` in a read-only in-memory session of the project at `root` with `sdk`; returns their values."
  [& args]
  (apply impl/eval-ro args))

(defn eval-rw
  "Like `eval-ro` in a session that may write."
  [& args]
  (apply impl/eval-rw args))

(defn projection-problems "Delegates to `kimun.project-session.core/projection-problems`; see the component interface." [& args] (apply impl/projection-problems args))

(defn reload-from-disk! "Delegates to `kimun.project-session.core/reload-from-disk!`; see the component interface." [& args] (apply impl/reload-from-disk! args))
