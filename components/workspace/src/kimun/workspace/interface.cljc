(ns kimun.workspace.interface
  "Public interface of `workspace`: delegating wrappers over `kimun.workspace.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.workspace.core :as impl]))

(defn close-sessions! "Delegates to `kimun.workspace.core/close-sessions!`; see the component interface." [& args] (apply impl/close-sessions! args))

(defn current-signature! "Delegates to `kimun.workspace.core/current-signature!`; see the component interface." [& args] (apply impl/current-signature! args))

(defn ensure-session! "Delegates to `kimun.workspace.core/ensure-session!`; see the component interface." [& args] (apply impl/ensure-session! args))

(defn eval-in-session "Delegates to `kimun.workspace.core/eval-in-session`; see the component interface." [& args] (apply impl/eval-in-session args))

(defn session-key "Delegates to `kimun.workspace.core/session-key`; see the component interface." [& args] (apply impl/session-key args))

(defn sessions-status "Delegates to `kimun.workspace.core/sessions-status`; see the component interface." [& args] (apply impl/sessions-status args))

(defn summary "Delegates to `kimun.workspace.core/summary`; see the component interface." [& args] (apply impl/summary args))

(defn sync-after-command! "Delegates to `kimun.workspace.core/sync-after-command!`; see the component interface." [& args] (apply impl/sync-after-command! args))

(defn add-declaration! "Delegates to `kimun.workspace.core/add-declaration!`; see the component interface." [& args] (apply impl/add-declaration! args))

(defn cached-declare-read! "Delegates to `kimun.workspace.core/cached-declare-read!`; see the component interface." [& args] (apply impl/cached-declare-read! args))

(defn lend-session! "Delegates to `kimun.workspace.core/lend-session!`; see the component interface." [& args] (apply impl/lend-session! args))

(defn new-state "Delegates to `kimun.workspace.core/new-state`; see the component interface." [& args] (apply impl/new-state args))

(defn remove-declaration! "Delegates to `kimun.workspace.core/remove-declaration!`; see the component interface." [& args] (apply impl/remove-declaration! args))
