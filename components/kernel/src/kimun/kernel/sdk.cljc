(ns kimun.kernel.sdk
  "The canonical reference string of the SDK: `ref`."
  (:require [kimun.kernel.interface.ref :as ref]))

(def ^:private catalog
  [{:name "ref"
    :signature "(ref s) | (ref m)"
    :category "refs"
    :read-only true
    :doc "Parse a canonical reference string (term, at:, doc:, files:, generated:, prop:, rel:, view:) into {:kind ...}, or render such a map back to its string."
    :example "(ref \"at:src/kimun/kernel/graph/db.cljc#[{:ns \\\"kimun.kernel.graph.db\\\"}]\")"}])

(defn- fns
  "The functions of the `ref` group over the session context."
  [_]
  {'ref
   (fn [x]
     (if (string? x) (ref/parse x) (ref/render x)))})

(def group
  "The `ref` functions of the SDK: `{:name :catalog :fns}`."
  {:name "ref"
   :catalog catalog
   :fns fns})
