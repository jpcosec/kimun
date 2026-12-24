(ns kimun.name-resolution.interface.gate
  "Public interface of the `declare` component sub-namespace `gate`: delegating wrappers over `kimun.name-resolution.gate` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.name-resolution.gate :as impl]))

(def canonical-relations "Delegates to `kimun.name-resolution.gate/canonical-relations`; see the component interface." impl/canonical-relations)

(defn check-store-ns-args "Delegates to `kimun.name-resolution.gate/check-store-ns-args`; see the component interface." [& args] (apply impl/check-store-ns-args args))

(def denied-symbols "Delegates to `kimun.name-resolution.gate/denied-symbols`; see the component interface." impl/denied-symbols)

(defn ex->decl-error "Delegates to `kimun.name-resolution.gate/ex->decl-error`; see the component interface." [& args] (apply impl/ex->decl-error args))

(defn expand-shape-key "Delegates to `kimun.name-resolution.gate/expand-shape-key`; see the component interface." [& args] (apply impl/expand-shape-key args))

(defn load-vocab-source "Delegates to `kimun.name-resolution.gate/load-vocab-source`; see the component interface." [& args] (apply impl/load-vocab-source args))

(def no-local-macro-syms "Delegates to `kimun.name-resolution.gate/no-local-macro-syms`; see the component interface." impl/no-local-macro-syms)

(defn plan-tolerant-sources "Delegates to `kimun.name-resolution.gate/plan-tolerant-sources`; see the component interface." [& args] (apply impl/plan-tolerant-sources args))

(defn scan-canon-usage "Delegates to `kimun.name-resolution.gate/scan-canon-usage`; see the component interface." [& args] (apply impl/scan-canon-usage args))

(defn sha256-hex20 "Delegates to `kimun.name-resolution.gate/sha256-hex20`; see the component interface." [& args] (apply impl/sha256-hex20 args))

(defn vocab-context? "Delegates to `kimun.name-resolution.gate/vocab-context?`; see the component interface." [& args] (apply impl/vocab-context? args))

(def vocabulary-symbols "Delegates to `kimun.name-resolution.gate/vocabulary-symbols`; see the component interface." impl/vocabulary-symbols)

(def builtin-relations
  "Kernel built-in relations accepted without local or imported declaration."
  impl/builtin-relations)
