(ns kimun.projection.interface.merge
  "Public interface of the `projection` component sub-namespace `merge`:
   delegating wrapper over `kimun.projection.merge/merge3`."
  (:require [kimun.projection.merge :as impl]))

(defn merge3 "Delegates to `kimun.projection.merge/merge3`; see the component interface." [& args] (apply impl/merge3 args))
