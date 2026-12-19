(ns kimun.runtime.interface.workspace
  "Public interface of the `runtime` component sub-namespace `workspace`: delegating wrappers over `kimun.runtime.workspace` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.runtime.workspace :as impl]))

(defn close-sessions! "Delegates to `kimun.runtime.workspace/close-sessions!`; see the component interface." [& args] (apply impl/close-sessions! args))

(defn current-signature! "Delegates to `kimun.runtime.workspace/current-signature!`; see the component interface." [& args] (apply impl/current-signature! args))

(defn ensure-decl-graph! "Delegates to `kimun.runtime.workspace/ensure-decl-graph!`; see the component interface." [& args] (apply impl/ensure-decl-graph! args))

(defn ensure-session! "Delegates to `kimun.runtime.workspace/ensure-session!`; see the component interface." [& args] (apply impl/ensure-session! args))

(defn eval-in-session "Delegates to `kimun.runtime.workspace/eval-in-session`; see the component interface." [& args] (apply impl/eval-in-session args))

(defn file-stat "Delegates to `kimun.runtime.workspace/file-stat`; see the component interface." [& args] (apply impl/file-stat args))

(defn patch-declare-read-cache! "Delegates to `kimun.runtime.workspace/patch-declare-read-cache!`; see the component interface." [& args] (apply impl/patch-declare-read-cache! args))

(defn reload-session! "Delegates to `kimun.runtime.workspace/reload-session!`; see the component interface." [& args] (apply impl/reload-session! args))

(defn session-key "Delegates to `kimun.runtime.workspace/session-key`; see the component interface." [& args] (apply impl/session-key args))

(defn sessions-status "Delegates to `kimun.runtime.workspace/sessions-status`; see the component interface." [& args] (apply impl/sessions-status args))

(defn sparql "Delegates to `kimun.runtime.workspace/sparql`; see the component interface." [& args] (apply impl/sparql args))

(defn summary "Delegates to `kimun.runtime.workspace/summary`; see the component interface." [& args] (apply impl/summary args))

(defn sync-after-command! "Delegates to `kimun.runtime.workspace/sync-after-command!`; see the component interface." [& args] (apply impl/sync-after-command! args))

(defn sync-sessions-after-add! "Delegates to `kimun.runtime.workspace/sync-sessions-after-add!`; see the component interface." [& args] (apply impl/sync-sessions-after-add! args))
