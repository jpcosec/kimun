(ns kimun.ops.interface.grammar
  "Public interface of `ops` sub-namespace `grammar`: delegating wrapper over
   `kimun.ops.grammar/grammar-db`."
  (:require [kimun.ops.grammar :as impl]))

(defn grammar-db "Delegates to `kimun.ops.grammar/grammar-db`." [& args] (apply impl/grammar-db args))
