(ns kimun.runtime.interface.plugins
  "Public interface of the `runtime` component sub-namespace `plugins`: delegating wrappers over `kimun.runtime.plugins` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.runtime.plugins :as impl]))

(defn apply-incremental-files! "Delegates to `kimun.runtime.plugins/apply-incremental-files!`; see the component interface." [& args] (apply impl/apply-incremental-files! args))

(defn dispatch-governed "Delegates to `kimun.runtime.plugins/dispatch-governed`; see the component interface." [& args] (apply impl/dispatch-governed args))

(defn dispatch-governed-in-session "Delegates to `kimun.runtime.plugins/dispatch-governed-in-session`; see the component interface." [& args] (apply impl/dispatch-governed-in-session args))

(defn eval-command "Delegates to `kimun.runtime.plugins/eval-command`; see the component interface." [& args] (apply impl/eval-command args))

(defn governed-mcp-tools "Delegates to `kimun.runtime.plugins/governed-mcp-tools`; see the component interface." [& args] (apply impl/governed-mcp-tools args))

(defn has-project-sources? "Delegates to `kimun.runtime.plugins/has-project-sources?`; see the component interface." [& args] (apply impl/has-project-sources? args))

(defn open-project-session "Delegates to `kimun.runtime.plugins/open-project-session`; see the component interface." [& args] (apply impl/open-project-session args))

(defn plugins-dispatch "Delegates to `kimun.runtime.plugins/plugins-dispatch`; see the component interface." [& args] (apply impl/plugins-dispatch args))

(defn projection-post-db-fn "Delegates to `kimun.runtime.plugins/projection-post-db-fn`; see the component interface." [& args] (apply impl/projection-post-db-fn args))

(defn reading-assert-ops "Delegates to `kimun.runtime.plugins/reading-assert-ops`; see the component interface." [& args] (apply impl/reading-assert-ops args))

(defn project-sources "Delegates to `kimun.runtime.plugins/project-sources`; see the component interface." [& args] (apply impl/project-sources args))

(defn project-reader "Delegates to `kimun.runtime.plugins/project-reader`; see the component interface." [& args] (apply impl/project-reader args))

(defn project-root "Delegates to `kimun.runtime.plugins/project-root`; see the component interface." [& args] (apply impl/project-root args))

(defn repo-files "Delegates to `kimun.runtime.plugins/repo-files`; see the component interface." [& args] (apply impl/repo-files args))

(defn safe-data "Delegates to `kimun.runtime.plugins/safe-data`; see the component interface." [& args] (apply impl/safe-data args))

(def spec "Delegates to `kimun.runtime.plugins/spec`; see the component interface." impl/spec)

(defn session-backend "Delegates to `kimun.runtime.plugins/session-backend`; see the component interface." [& args] (apply impl/session-backend args))

(defn types-dispatch "Delegates to `kimun.runtime.plugins/types-dispatch`; see the component interface." [& args] (apply impl/types-dispatch args))

(defn view-dispatch "Delegates to `kimun.runtime.plugins/view-dispatch`; see the component interface." [& args] (apply impl/view-dispatch args))

(defn with-project-session "Delegates to `kimun.runtime.plugins/with-project-session`; see the component interface." [& args] (apply impl/with-project-session args))
