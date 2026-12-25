(ns kimun.package-scaffold.sdk
  "The package scaffold of the SDK: `pkg-new!`."
  (:require [kimun.kernel.interface.err :as err]
            [kimun.package-scaffold.interface.package-scaffold :as ops-pkg]))

(def ^:private catalog
  [{:name "pkg-new!"
    :signature "(pkg-new! {:ring <1|2|3|4> :id pkg/name})"
    :category "packages"
    :read-only false
    :doc "Generate a per-ring package skeleton (pkg.edn, starter source, contract tests) under kimun/packages/ and verify with pkg-check."
    :example "(pkg-new! {:ring 3 :id 'demo/views})"}])

(defn- fns
  "The functions of the `scaffold` group over the session context."
  [{:keys [root allow-writes?]}]
  (let [ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))]
      {'pkg-new!
       (fn [opts]
         (ensure-writable! "pkg-new!")
         (ops-pkg/create-package! root (or opts {})))}))

(def group
  "The `scaffold` functions of the SDK: `{:name :catalog :fns}`."
  {:name "scaffold"
   :catalog catalog
   :fns fns})
