(ns kimun.source-reading.interface.reading
  "Public interface of the `declare` component sub-namespace `reading`: delegating wrappers over `kimun.source-reading.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.source-reading.core :as impl]))

(defn combine "Delegates to `kimun.source-reading.core/combine`; see the component interface." [& args] (apply impl/combine args))

(def doc-of "Delegates to `kimun.source-reading.core/doc-of`; see the component interface." impl/doc-of)

(defn run "Delegates to `kimun.source-reading.core/run`; see the component interface." [& args] (apply impl/run args))

(defn matched-files "Delegates to `kimun.source-reading.core/matched-files`; see the component interface." [& args] (apply impl/matched-files args))
