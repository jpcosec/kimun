(ns kimun.code-mode.interface.code-mode
  "Public interface of the `code-mode` component sub-namespace `code-mode`: delegating wrappers over `kimun.code-mode.code-mode` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.code-mode.process :as process]
            [kimun.code-mode.code-mode :as impl]))

(def max-output-bytes "Delegates to `kimun.code-mode.code-mode/max-output-bytes`; see the component interface." impl/max-output-bytes)

(def default-timeout-ms "Delegates to `kimun.code-mode.code-mode/default-timeout-ms`; see the component interface." impl/default-timeout-ms)

(def catalog "Delegates to `kimun.code-mode.code-mode/catalog`; see the component interface." impl/catalog)

(defn eval-code "Delegates to `kimun.code-mode.code-mode/eval-code`; see the component interface." [& args] (apply impl/eval-code args))

(def timeout-env-var "Delegates to `kimun.code-mode.process/timeout-env-var`; see the component interface." process/timeout-env-var)

(def startup-timeout-ms "Delegates to `kimun.code-mode.process/startup-timeout-ms`; see the component interface." process/startup-timeout-ms)

(defn timeout-ms-of "Delegates to `kimun.code-mode.process/timeout-ms-of`; see the component interface." [& args] (apply process/timeout-ms-of args))

(defn kill-process-tree! "Delegates to `kimun.code-mode.process/kill-process-tree!`; see the component interface." [& args] (apply process/kill-process-tree! args))
