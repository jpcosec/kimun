(ns kimun.specir-core.interface
  "Public interface of the `specir-core` component: delegating wrappers over
   `kimun.specir-core.core` for the closed Ring 1 DSL over `graph` (`D9`)."
  (:require [kimun.specir-core.core :as impl]))

(def context-name "Delegates to `kimun.specir-core.core/context-name`." impl/context-name)
(def primitive-kinds "Delegates to `kimun.specir-core.core/primitive-kinds`." impl/primitive-kinds)
(def specir-relations "Delegates to `kimun.specir-core.core/specir-relations`." impl/specir-relations)
(def primitives "Delegates to `kimun.specir-core.core/primitives`." impl/primitives)

(defn init-db "Delegates to `kimun.specir-core.core/init-db`." [& args] (apply impl/init-db args))
(defn def-class "Delegates to `kimun.specir-core.core/def-class`." [& args] (apply impl/def-class args))
(defn def-interface "Delegates to `kimun.specir-core.core/def-interface`." [& args] (apply impl/def-interface args))
(defn def-port "Delegates to `kimun.specir-core.core/def-port`." [& args] (apply impl/def-port args))
(defn def-brick "Delegates to `kimun.specir-core.core/def-brick`." [& args] (apply impl/def-brick args))
(defn def-piece "Delegates to `kimun.specir-core.core/def-piece`." [& args] (apply impl/def-piece args))
(defn def-datatype "Delegates to `kimun.specir-core.core/def-datatype`." [& args] (apply impl/def-datatype args))
(defn def-field "Delegates to `kimun.specir-core.core/def-field`." [& args] (apply impl/def-field args))
(defn def-effect "Delegates to `kimun.specir-core.core/def-effect`." [& args] (apply impl/def-effect args))
(defn def-constraint "Delegates to `kimun.specir-core.core/def-constraint`." [& args] (apply impl/def-constraint args))
(defn def-anchor "Delegates to `kimun.specir-core.core/def-anchor`." [& args] (apply impl/def-anchor args))
(defn def-doc "Delegates to `kimun.specir-core.core/def-doc`." [& args] (apply impl/def-doc args))
(defn connect "Delegates to `kimun.specir-core.core/connect`." [& args] (apply impl/connect args))
(defn compile-spec "Delegates to `kimun.specir-core.core/compile-spec`." [& args] (apply impl/compile-spec args))
(defn check-spec "Delegates to `kimun.specir-core.core/check-spec`." [& args] (apply impl/check-spec args))
