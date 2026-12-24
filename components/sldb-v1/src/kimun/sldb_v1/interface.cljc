(ns kimun.sldb-v1.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.sldb-v1.core :as impl]))

(defn ingest "Delegates to `kimun.sldb-v1.core/ingest`; see the component interface." [& args] (apply impl/ingest args))
