(ns kimun.semantic-engine.interface-test
  "The public `semantic-engine` interface exposes `close`, so a consumer can stop the semantic
   engine (the Python adapter process) without requiring `kimun.semantic-engine.engine`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.semantic-engine.engine :as impl]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(deftest close-is-public-and-calls-the-protocol-method
  (let [closed (atom 0)
        fake (reify impl/SemanticEngine
               (close [_] (swap! closed inc) :closed))]
    (is (= :closed (semantic/close fake)))
    (is (= 1 @closed))))
