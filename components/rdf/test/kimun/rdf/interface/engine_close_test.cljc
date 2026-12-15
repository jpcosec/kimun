(ns kimun.rdf.interface.engine-close-test
  "The public `rdf` interface exposes `close`, so a consumer can stop the semantic
   engine (the Python adapter process) without requiring `kimun.rdf.engine`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.rdf.engine :as impl]
            [kimun.rdf.interface.engine :as engine]))

(deftest close-is-public-and-calls-the-protocol-method
  (let [closed (atom 0)
        fake (reify impl/SemanticEngine
               (close [_] (swap! closed inc) :closed))]
    (is (= :closed (engine/close fake)))
    (is (= 1 @closed))))
