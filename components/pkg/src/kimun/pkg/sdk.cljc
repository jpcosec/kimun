(ns kimun.pkg.sdk
  "The package check of the SDK: `pkg-check`."
  (:require [kimun.pkg.interface.resolver :as pkg-resolver]))

(def ^:private catalog
  [{:name "pkg-check"
    :signature "(pkg-check) | (pkg-check {:ring N})"
    :category "packages"
    :read-only true
    :doc "Discover, validate, and topologically resolve bundled (`resources/kimun/vocab/packages`), project (`kimun/packages`), and locked (`kimun.lock.edn`) packages strictly by ring (1 -> 2 -> 3 -> 4), checking ring monotonicity, allowed capabilities, quarantine rules, cycles outside Ring 1, and entry SHA-256 hashes. Optional `:ring` filters the returned `:packages` and `:order`."
    :example "(pkg-check)"}])

(defn- fns
  "The functions of the `packages` group over the session context."
  [{:keys [root]}]
  {'pkg-check
   (fn
     ([] (pkg-resolver/check-project root {}))
     ([opts] (pkg-resolver/check-project root (or opts {}))))})

(def group
  "The `packages` functions of the SDK: `{:name :catalog :fns}`."
  {:name "packages"
   :catalog catalog
   :fns fns})
