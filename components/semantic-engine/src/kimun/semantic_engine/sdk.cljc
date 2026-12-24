(ns kimun.semantic-engine.sdk
  "The health of the semantic engine in the SDK: `semantic-health`."
  (:require [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def ^:private catalog
  [{:name "semantic-health"
    :signature "(semantic-health)"
    :category "semantic"
    :read-only true
    :doc "Start (or reuse) the long-lived semantic adapter (adapters/semantic/, python -m kimun_semantic over stdio) and return its health: {:python :rdflib :owlrl :pyshacl :pyoxigraph :pid}. Fails with semantic/unavailable when its interpreter ($KIMUN_SEMANTIC_PYTHON, else adapters/semantic/.venv/bin/python) is missing."
    :example "(semantic-health)"}])

(defn- fns
  "The functions of the `semantic-engine` group over the session context."
  [_]
  {'semantic-health
   (fn [] (semantic/health (semantic/engine)))})

(def group
  "The `semantic-engine` functions of the SDK: `{:name :catalog :fns}`."
  {:name "semantic-engine"
   :catalog catalog
   :fns fns})
