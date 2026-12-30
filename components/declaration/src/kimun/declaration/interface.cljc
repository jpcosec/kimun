(ns kimun.declaration.interface
  "Public interface of the `declare` component sub-namespace `declare`: delegating wrappers over `kimun.declaration.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.declaration.core :as impl]))

(defn new-file-text "Delegates to `kimun.declaration.core/new-file-text`; see the component interface." [& args] (apply impl/new-file-text args))
(defn authored "Delegates to `kimun.declaration.core/authored`; see the component interface." [& args] (apply impl/authored args))

(defn build-decl-graph "Delegates to `kimun.declaration.core/build-decl-graph`; see the component interface." [& args] (apply impl/build-decl-graph args))

(defn count-forms "Delegates to `kimun.declaration.core/count-forms`; see the component interface." [& args] (apply impl/count-forms args))

(def eval-cache* "Delegates to `kimun.declaration.core/eval-cache*`; see the component interface." impl/eval-cache*)

(defn header-of "Delegates to `kimun.declaration.core/header-of`; see the component interface." [& args] (apply impl/header-of args))

(defn read-declarations "Delegates to `kimun.declaration.core/read-declarations`; see the component interface." [& args] (apply impl/read-declarations args))

(defn read-project "Delegates to `kimun.declaration.core/read-project`; see the component interface." [& args] (apply impl/read-project args))

(defn read-project-affected "Delegates to `kimun.declaration.core/read-project-affected`; see the component interface." [& args] (apply impl/read-project-affected args))

(defn read-project-tolerant "Delegates to `kimun.declaration.core/read-project-tolerant`; see the component interface." [& args] (apply impl/read-project-tolerant args))

(defn readers "Delegates to `kimun.declaration.core/readers`; see the component interface." [& args] (apply impl/readers args))

(defn recipes "Delegates to `kimun.declaration.core/recipes`; see the component interface." [& args] (apply impl/recipes args))

(defn generated-sets "Delegates to `kimun.declaration.core/generated-sets`; see the component interface." [& args] (apply impl/generated-sets args))

(defn interactive "Delegates to `kimun.declaration.core/interactive`; see the component interface." [& args] (apply impl/interactive args))

(defn ops "Delegates to `kimun.declaration.core/ops`; see the component interface." [& args] (apply impl/ops args))

(defn read-sources "Delegates to `kimun.declaration.core/read-sources`; see the component interface." [& args] (apply impl/read-sources args))

(defn strip-matching-form "Delegates to `kimun.declaration.core/strip-matching-form`; see the component interface." [& args] (apply impl/strip-matching-form args))

(defn validate-file-in-graph "Delegates to `kimun.declaration.core/validate-file-in-graph`; see the component interface." [& args] (apply impl/validate-file-in-graph args))

(defn collect
  "Runs `f` (a call of a reader, made AFTER its file finished evaluating) on a limited thread (`run-limited`, `timeout-ms`, attributed to `file`) and returns the propositions that the relation uses inside it emitted, `[p…]` without their return value (ignored); what `f` returns is dropped."
  [& args]
  (apply impl/collect args))

(defn env-timeout-ms
  "Delegates to `kimun.declaration.core/env-timeout-ms`; the one place `$KIMUN_DECLARE_TIMEOUT_MS` is read and parsed."
  [& args]
  (apply impl/env-timeout-ms args))

(defn effective-timeout-ms
  "Delegates to `kimun.declaration.core/effective-timeout-ms`; the limit for each file when the caller passes none."
  [& args]
  (apply impl/effective-timeout-ms args))

(defn reading-by
  "The `:by` of what the reader `r` (an entry of `readers`) emits: `\"reading <file>:<line>\"`, the position of its `(reading …)` declaration (principle 4: the author of an action is whoever declared the rule)."
  [& args]
  (apply impl/reading-by args))

(defn run-limited
  "Calls `f` on a daemon thread and waits for it, cutting the wait when the CPU the evaluation spent reaches `timeout-ms` (or the fixed wall-clock cap for what only waits); returns its value, rethrows what it threw, or raises `declare/timeout` for `file` with `:limit :cpu` or `:wall`."
  [& args]
  (apply impl/run-limited args))
