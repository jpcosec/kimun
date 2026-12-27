(ns kimun.views.interface.views
  "Public interface of the `views` component sub-namespace `views`: delegating wrappers over `kimun.views.views` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.views.views :as impl]))

(def projection-descriptor "Delegates to `kimun.views.views/projection-descriptor`; see the component interface." impl/projection-descriptor)

(defn relation-ancestors "Delegates to `kimun.views.views/relation-ancestors`; see the component interface." [& args] (apply impl/relation-ancestors args))

(defn relation-name "Delegates to `kimun.views.views/relation-name`; see the component interface." [& args] (apply impl/relation-name args))

(defn declared-titles "Delegates to `kimun.views.views/declared-titles`; see the component interface." [db] (impl/declared-titles db))

(defn local-ids "Delegates to `kimun.views.views/local-ids`; see the component interface." [db] (impl/local-ids db))

(defn view-data "Delegates to `kimun.views.views/view-data`; see the component interface." [& args] (apply impl/view-data args))
