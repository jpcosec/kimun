(ns kimun.specir-core.interface
  "Public interface of the `specir-core` component: delegating wrappers over
   `kimun.specir-core.core` for the closed Ring 1 DSL over `graph` (`D9`)."
  (:require [kimun.specir-core.core :as impl]))

(def context-name "Delegates to `kimun.specir-core.core/context-name`." impl/context-name)
(def primitives "Delegates to `kimun.specir-core.core/primitives`." impl/primitives)

(defn compile-spec "Delegates to `kimun.specir-core.core/compile-spec`." [& args] (apply impl/compile-spec args))
(defn check-spec "Delegates to `kimun.specir-core.core/check-spec`." [& args] (apply impl/check-spec args))
