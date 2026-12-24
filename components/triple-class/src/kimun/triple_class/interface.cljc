(ns kimun.triple-class.interface
  "Public interface of the `triple-class` component: delegating wrappers over `kimun.triple-class.core`; callers require only this namespace."
  (:require [kimun.triple-class.core :as impl]))

(defn compose-class "Delegates to `kimun.triple-class.core/compose-class`; see the component interface." [& args] (apply impl/compose-class args))

(defn compact-instance "Delegates to `kimun.triple-class.core/compact-instance`; see the component interface." [& args] (apply impl/compact-instance args))

(defn expand-instance "Delegates to `kimun.triple-class.core/expand-instance`; see the component interface." [& args] (apply impl/expand-instance args))

(defn match-class "Delegates to `kimun.triple-class.core/match-class`; see the component interface." [& args] (apply impl/match-class args))

(defn project-subgraph->markdown "Delegates to `kimun.triple-class.core/project-subgraph->markdown`; see the component interface." [& args] (apply impl/project-subgraph->markdown args))
