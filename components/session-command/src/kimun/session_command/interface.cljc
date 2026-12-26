(ns kimun.session-command.interface
  "Runs the commands a session offers and lists them."
  (:require [kimun.session-command.core :as impl]
            [kimun.session-command.repl :as repl]))

(defn dispatch-governed
  "Looks up and executes a project-governed plugin command (`group` / `sub`) in `<root>/kimun/` or pinned via `kimun.lock.edn`."
  [& args]
  (apply impl/dispatch-governed args))

(defn dispatch-governed-in-session
  "Looks up and executes governed plugin command (`group` / `sub`) against an already-open `session`."
  [& args]
  (apply impl/dispatch-governed-in-session args))

(defn eval-command
  "Evaluates expression `args` (or `-f FILE`, or `--stdin`) against a live project session (`kimun eval` and direct `kimun '(...)'`)."
  [& args]
  (apply impl/eval-command args))

(defn governed-mcp-tools
  "Discovers governed plugin commands under `<cwd>/kimun/` or `kimun.lock.edn` marked `:mcp` truthy and returns MCP tool table entries `{:name :read-only :description :inputSchema :argv}`."
  [& args]
  (apply impl/governed-mcp-tools args))

(defn plugins-dispatch
  "Dispatches `kimun plugins [list|show NAME]`."
  [& args]
  (apply impl/plugins-dispatch args))

(defn repl-dispatch
  "Dispatches `kimun repl [start]`: forms from `*in*` against one live session."
  [& args]
  (apply repl/dispatch args))

(def spec
  "Shared `babashka.cli` option specifications for `eval`, `repl`, `plugins`, and `types` plugin groups."
  impl/spec)

(defn types-dispatch
  "Dispatches `kimun types [list|check|compact]`."
  [& args]
  (apply impl/types-dispatch args))

(defn view-dispatch
  "Dispatches `kimun view export --view NAME|EDN --notation ID [--out FILE]`: the specIR spec YAML of the view drawn with the notation, checked by reading it back (SDK `export-check`), written to FILE confined under the project root, or returned as `:yaml` without `--out`. Lost relations are a warning; losing all of them fails."
  [& args]
  (apply impl/view-dispatch args))
