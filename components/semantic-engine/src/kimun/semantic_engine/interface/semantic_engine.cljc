(ns kimun.semantic-engine.interface.semantic-engine
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.semantic-engine.engine :as protocol]
            [kimun.semantic-engine.process :as process]))

(defn health
  "Delegates to `kimun.semantic-engine.engine/health`; see the component interface."
  [& args]
  (apply protocol/health args))

(defn isomorphic
  "Delegates to `kimun.semantic-engine.engine/isomorphic`; see the component interface."
  [& args]
  (apply protocol/isomorphic args))

(defn serialize
  "Delegates to `kimun.semantic-engine.engine/serialize`; see the component interface."
  [& args]
  (apply protocol/serialize args))

(defn reason
  "Delegates to `kimun.semantic-engine.engine/reason`; see the component interface."
  [& args]
  (apply protocol/reason args))

(defn sparql
  "Delegates to `kimun.semantic-engine.engine/sparql`; see the component interface."
  [& args]
  (apply protocol/sparql args))

(defn triples
  "Delegates to `kimun.semantic-engine.engine/triples`; see the component interface."
  [& args]
  (apply protocol/triples args))

(defn validate
  "Delegates to `kimun.semantic-engine.engine/validate`; see the component interface."
  [& args]
  (apply protocol/validate args))

(defn engine
  "Delegates to `kimun.semantic-engine.process/engine`; see the component interface."
  [& args]
  (apply process/engine args))

(defn python-path
  "Delegates to `kimun.semantic-engine.process/python-path`; see the component interface."
  [& args]
  (apply process/python-path args))

(defn repo-root
  "Delegates to `kimun.semantic-engine.process/repo-root`; see the component interface."
  [& args]
  (apply process/repo-root args))

;; Used from outside the workspace (legos stops the engine it started when a turn or a test ends).
(defn close
  "Delegates to `kimun.semantic-engine.engine/close`: stops the semantic engine (the Python adapter process)."
  [& args]
  (apply protocol/close args))
