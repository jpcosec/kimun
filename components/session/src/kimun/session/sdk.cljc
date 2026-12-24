(ns kimun.session.sdk
  "SDK functions over what the live session holds.")

(defn- fns
  "The functions of the `session` group over the session context."
  [{:keys [session-box]}]
  {'declaration-errors
   (fn []
     (vec (or (:declaration-errors @(:state @session-box)) [])))})

(def group
  "The `session` functions of the SDK: `{:name :catalog :fns}`. Not listed in `sdk-catalog`."
  {:name "session"
   :catalog []
   :fns fns})
