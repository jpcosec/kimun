(ns kimun.base.interface.schema
  "Public interface of the `base` component sub-namespace `schema`: delegating
   wrappers over `kimun.base.schema` for declarative EDN validation and JSON Schema
   projection."
  (:require [kimun.base.schema :as impl]))

(defn validate "Delegates to `kimun.base.schema/validate`; see the component interface." [& args] (apply impl/validate args))

(defn valid? "Delegates to `kimun.base.schema/valid?`; see the component interface." [& args] (apply impl/valid? args))

(defn assert-valid! "Delegates to `kimun.base.schema/assert-valid!`; see the component interface." [& args] (apply impl/assert-valid! args))

(defn schema->json-schema "Delegates to `kimun.base.schema/schema->json-schema`; see the component interface." [& args] (apply impl/schema->json-schema args))
