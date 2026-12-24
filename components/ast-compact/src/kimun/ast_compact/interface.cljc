(ns kimun.ast-compact.interface
  "Compacts the AST of a file and infers its structure."
  (:require [kimun.ast-compact.core :as impl]))

(defn cluster-structures "Delegates to `kimun.ast-compact.core/cluster-structures`; see the component interface." [& args] (apply impl/cluster-structures args))

(defn compact-ast "Delegates to `kimun.ast-compact.core/compact-ast`; see the component interface." [& args] (apply impl/compact-ast args))

(defn infer-structure "Delegates to `kimun.ast-compact.core/infer-structure`; see the component interface." [& args] (apply impl/infer-structure args))
