(ns kimun.declaration-files.sdk
  "Retracting a persisted proposition from the SDK: `retract!`."
  (:require [kimun.proposition.interface :as props]
            [kimun.host.interface :as host]
            [clojure.string :as str]
            [kimun.action.interface.hooks :as hooks]
            [kimun.kernel.interface.err :as err]
            [kimun.declaration-files.interface.declaration-files :as ops-decl]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.session.interface.session :as session]
            [kimun.journal.interface.journal :as activity]
            [kimun.git.interface :as git]
            [kimun.project-files.interface.project-files :as sdk-files]))

(def ^:private catalog
  [{:name "retract!"
    :signature "(retract! prop-id) | (retract! prop-id {:by author :actor author :reason why :group g})"
    :category "authoring"
    :read-only false
    :doc "Retract a persisted proposition by id (with or without the prop: prefix; whole, or the start of it as in certainty): remove the form that declares it from its kimun/*.clj file (declare remove, through the K1 funnel, op :retract!) and reload, so the removal holds after reload!. A proposition that lives only in the session (assert-prop scratch, :calculated) fails with :persist/not-persisted and nothing is written. :by/:actor, :reason and :group pass to the activity; the answer carries :retracted, :removed true, :file, :propositions and :activity."
    :example "(retract! \"prop:<id>\" {:reason \"withdrawn\"})"}])

(defn- fns
  "The functions of the `retract` group over the session context."
  [{:keys [root session-box allow-writes? reload-fn]}]
  (let [reload-fn (activity/mirrored-reload root session-box reload-fn)
        ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        author-of (fn [by] (git/sdk-author root by))
        target-context (fn [to] (writer/target-context root read-now to))
        retract-impl! (fn [prop-id opts]
                        (ensure-writable! "retract!")
                        (let [raw (str prop-id)
                              db (current-db)
                              id (props/whole-id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                                                 (map :id (:propositions db)))
                              p (first (filter #(= id (:id %)) (:propositions db)))]
                          (when-not p
                            (err/raise :action/unknown-proposal (str "no proposition " (pr-str id)) {:id id}))
                          (let [file (get-in p [:at :file])]
                            (when-not file
                              (err/raise :persist/not-persisted
                                         (str "proposition " id " is not declared in any kimun/*.clj file: it lives only in this session (assert! persists a proposition; assert-prop is session-only)")
                                         {:id id}))
                            (let [tctx (target-context file)
                                  form (hooks/proposal-form (assoc p :context tctx))
                                  by (author-of (or (:by opts) (:actor opts)))
                                  res (ops-decl/remove-form! [form]
                                                             {:to file :by by :actor by :reason (:reason opts)
                                                              :group (:group opts) :op :retract!}
                                                             {:cwd (str root) :env (host/env-map)})
                                  data (:data res)]
                              (when-not (:removed data)
                                (err/raise :persist/not-persisted
                                           (str "the form declaring " id " was not found in " file)
                                           {:id id :file file :form form}))
                              (writer/invoke-reload! reload-fn [file])
                              (-> data (dissoc :root) (assoc :retracted id :removed true :proposition p))))))]
      {'retract!
       (fn
         ([prop-id] (retract-impl! prop-id {}))
         ([prop-id opts] (retract-impl! prop-id (or opts {}))))}))

(def group
  "The `retract` functions of the SDK: `{:name :catalog :fns}`."
  {:name "retract"
   :catalog catalog
   :fns fns})
