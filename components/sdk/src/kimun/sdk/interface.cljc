(ns kimun.sdk.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.sdk.catalog :as catalog]
            [kimun.sdk.core :as impl]))

(defn anchor-standing "Delegates to `kimun.sdk.core/anchor-standing`; see the component interface." [& args] (apply impl/anchor-standing args))

(defn make-sdk-fns "Delegates to `kimun.sdk.core/make-sdk-fns`; see the component interface." [& args] (apply impl/make-sdk-fns args))

(def entries
  "The catalog of the SDK: one entry per function, with its signature and an example."
  catalog/entries)
