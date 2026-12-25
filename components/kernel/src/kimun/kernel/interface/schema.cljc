(ns kimun.kernel.interface.schema
  "Public interface of the `kernel` component sub-namespace `schema`: delegating
   wrappers over `kimun.kernel.schema` for declarative EDN validation and JSON Schema
   projection."
  (:require [kimun.kernel.schema :as impl]))

(defn valid? "Delegates to `kimun.kernel.schema/valid?`; see the component interface." [& args] (apply impl/valid? args))

(defn assert-valid! "Delegates to `kimun.kernel.schema/assert-valid!`; see the component interface." [& args] (apply impl/assert-valid! args))

(defn schema->json-schema "Delegates to `kimun.kernel.schema/schema->json-schema`; see the component interface." [& args] (apply impl/schema->json-schema args))
