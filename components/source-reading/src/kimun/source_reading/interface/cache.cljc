(ns kimun.source-reading.interface.cache
  "Public interface of the `declare` component sub-namespace `reading-cache`: delegating wrappers over `kimun.source-reading.cache` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.source-reading.cache :as impl]))

(defn open-cache "Delegates to `kimun.source-reading.cache/open-cache`; see the component interface." [& args] (apply impl/open-cache args))
