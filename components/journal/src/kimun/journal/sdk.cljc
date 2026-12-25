(ns kimun.journal.sdk
  "SDK functions over the record of writes: the activities and the reload that rebuilds them."
  (:require [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.journal.interface.journal :as activity]
            [kimun.session.interface.session :as session]))

(def ^:private catalog
  [{:name "activities"
    :signature "(activities) | (activities {:group g :actor a :path p :since iso})"
    :category "authoring"
    :read-only true
    :doc "List the provenance activities of the project (every write recorded by the funnel: :id :actor :op :at :reason? :group? :reverts? :entries), oldest first, optionally filtered by :group, :actor, :path or :since (ISO instant, inclusive)."
    :example "(activities {:group \"import\"})"}
   {:name "activity"
    :signature "(activity id)"
    :category "authoring"
    :read-only true
    :doc "The activity with the given id (:write/not-found when there is none)."
    :example "(activity \"<id>\")"}
   {:name "reload!"
    :signature "(reload!)"
    :category "meta"
    :read-only false
    :doc "Reload all kimun/*.clj declarations and (reading ...) assertions from disk into the live session."
    :example "(reload!)"}])

(defn- fns
  "The functions of the `journal` group over the session context."
  [{:keys [root session-box allow-writes? reload-fn]}]
  (let [reload-fn (activity/mirrored-reload root session-box reload-fn)
        ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        current-db #(session/box-db session-box)]
      {'reload!
       (fn []
         (ensure-writable! "reload!")
         (if reload-fn
           (reload-fn)
           (do (activity/rebuild-mirror! root @session-box)
               (db/summary (current-db)))))

       'activities
       (fn
         ([] (activity/filter-activities root {}))
         ([opts] (activity/filter-activities root (or opts {}))))

       'activity
       (fn [id] (activity/activity root id))}))

(def group
  "The `journal` functions of the SDK: `{:name :catalog :fns}`."
  {:name "journal"
   :catalog catalog
   :fns fns})
