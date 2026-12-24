(ns kimun.pdf.interface.ingest
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.pdf.ingest :as impl]))

(defn blocks "Delegates to `kimun.pdf.ingest/blocks`; see the component interface." [& args] (apply impl/blocks args))

(defn ingest! "Delegates to `kimun.pdf.ingest/ingest!`; see the component interface." [& args] (apply impl/ingest! args))
