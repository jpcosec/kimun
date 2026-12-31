(ns kimun.session.interface.session
  "Public interface of the `session` component sub-namespace `session`: delegating wrappers over `kimun.session.session` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.session.session :as impl]))


(defn apply-incremental! "Delegates to `kimun.session.session/apply-incremental!`; see the component interface." [& args] (apply impl/apply-incremental! args))

(defn close! "Delegates to `kimun.session.session/close!`; see the component interface." [& args] (apply impl/close! args))

(defn dispatch! "Delegates to `kimun.session.session/dispatch!`; see the component interface." [& args] (apply impl/dispatch! args))

(defn ensure-vocab! "Delegates to `kimun.session.session/ensure-vocab!`; see the component interface." [& args] (apply impl/ensure-vocab! args))

(defn file-db "Delegates to `kimun.session.session/file-db`; see the component interface." [& args] (apply impl/file-db args))

(defn eval! "Delegates to `kimun.session.session/eval!`; see the component interface." [& args] (apply impl/eval! args))

(defn hook-fn "Delegates to `kimun.session.session/hook-fn`; see the component interface." [& args] (apply impl/hook-fn args))

(defn open "Delegates to `kimun.session.session/open`; see the component interface." [& args] (apply impl/open args))

(defn reload! "Delegates to `kimun.session.session/reload!`; see the component interface." [& args] (apply impl/reload! args))

(defn snapshot "Delegates to `kimun.session.session/snapshot`; see the component interface." [& args] (apply impl/snapshot args))

(defn transact! "Delegates to `kimun.session.session/transact!`; see the component interface." [& args] (apply impl/transact! args))

(defn with-shape-violations-fn "Delegates to `kimun.session.session/with-shape-violations-fn`; see the component interface." [& args] (apply impl/with-shape-violations-fn args))

(defn box-db "Delegates to `kimun.session.session/box-db`; see the component interface." [& args] (apply impl/box-db args))

(defn box-store "Delegates to `kimun.session.session/box-store`; see the component interface." [& args] (apply impl/box-store args))

(defn query-fn "Delegates to `kimun.session.session/query-fn`; see the component interface." [& args] (apply impl/query-fn args))

(defn standing-fn "Delegates to `kimun.session.session/standing-fn`; see the component interface." [& args] (apply impl/standing-fn args))

(defn publish! "Delegates to `kimun.session.session/publish!`; see the component interface." [& args] (apply impl/publish! args))

(defn activities "Delegates to `kimun.session.session/activities`; see the component interface." [& args] (apply impl/activities args))

(defn backend-kind "Delegates to `kimun.session.session/backend-kind`; see the component interface." [& args] (apply impl/backend-kind args))

(defn store-warnings "Delegates to `kimun.session.session/store-warnings`; see the component interface." [& args] (apply impl/store-warnings args))

(defn open? "Delegates to `kimun.session.session/open?`; see the component interface." [& args] (apply impl/open? args))

(defn sci-context "Delegates to `kimun.session.session/sci-context`; see the component interface." [& args] (apply impl/sci-context args))

(defn remembered "Delegates to `kimun.session.session/remembered`; see the component interface." [& args] (apply impl/remembered args))

(defn remember! "Delegates to `kimun.session.session/remember!`; see the component interface." [& args] (apply impl/remember! args))
