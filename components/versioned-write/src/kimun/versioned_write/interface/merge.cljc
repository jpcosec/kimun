(ns kimun.versioned-write.interface.merge
  "Public interface of the `versioned-write` component sub-namespace `merge`:
   delegating wrapper over `kimun.versioned-write.merge/merge3`."
  (:require [kimun.versioned-write.merge :as impl]))

(defn merge3 "Delegates to `kimun.versioned-write.merge/merge3`; see the component interface." [& args] (apply impl/merge3 args))
