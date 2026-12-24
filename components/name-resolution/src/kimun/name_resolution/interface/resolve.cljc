(ns kimun.name-resolution.interface.resolve
  "Public interface of the `declare` component sub-namespace `resolve`: delegating wrappers over `kimun.name-resolution.resolve` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.name-resolution.resolve :as impl]))

(defn ambiguous-prefix-prelude "Delegates to `kimun.name-resolution.resolve/ambiguous-prefix-prelude`; see the component interface." [& args] (apply impl/ambiguous-prefix-prelude args))

(defn arg-form "Delegates to `kimun.name-resolution.resolve/arg-form`; see the component interface." [& args] (apply impl/arg-form args))

(defn auto-rel-prelude "Delegates to `kimun.name-resolution.resolve/auto-rel-prelude`; see the component interface." [& args] (apply impl/auto-rel-prelude args))

(defn build-scope "Delegates to `kimun.name-resolution.resolve/build-scope`; see the component interface." [& args] (apply impl/build-scope args))

(defn defined-terms-of "Delegates to `kimun.name-resolution.resolve/defined-terms-of`; see the component interface." [& args] (apply impl/defined-terms-of args))

(defn expand-projection-spec "Delegates to `kimun.name-resolution.resolve/expand-projection-spec`; see the component interface." [& args] (apply impl/expand-projection-spec args))

(defn expand-shape-val "Delegates to `kimun.name-resolution.resolve/expand-shape-val`; see the component interface." [& args] (apply impl/expand-shape-val args))

(defn load-default-prefixes "Delegates to `kimun.name-resolution.resolve/load-default-prefixes`; see the component interface." [& args] (apply impl/load-default-prefixes args))

(defn name-arg-form "Delegates to `kimun.name-resolution.resolve/name-arg-form`; see the component interface." [& args] (apply impl/name-arg-form args))

(defn resolve-name "Delegates to `kimun.name-resolution.resolve/resolve-name`; see the component interface." [& args] (apply impl/resolve-name args))

(defn resolve-query-pattern "Delegates to `kimun.name-resolution.resolve/resolve-query-pattern`; see the component interface." [& args] (apply impl/resolve-query-pattern args))

(defn scan-local-defs "Delegates to `kimun.name-resolution.resolve/scan-local-defs`; see the component interface." [& args] (apply impl/scan-local-defs args))

(defn scoped-bindings "Delegates to `kimun.name-resolution.resolve/scoped-bindings`; see the component interface." [& args] (apply impl/scoped-bindings args))
