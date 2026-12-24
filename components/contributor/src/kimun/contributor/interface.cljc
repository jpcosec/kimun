(ns kimun.contributor.interface
  "Who can answer a request for contributions (a model, or a stub that reads them from a file)
   and the registry that names them."
  (:require [kimun.contributor.core :as impl]))

(defn lookup
  "The contributor named `nm` in `extra` (a map) or the registry, else `:action/unknown-contributor`."
  [& args]
  (apply impl/lookup args))
