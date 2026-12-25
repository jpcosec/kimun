(ns kimun.source-reading.sdk
  "SDK functions that measure the anchors of the propositions: anchors, certainty, consequences and views."
  (:require [clojure.string :as str]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.git.interface :as git]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]
            [kimun.views.interface.views :as views]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn- with-certainty
  "Annotates the answer `vd` of `views/view-data` with the certainty map `cert`
   (`support/certainty`): every node with supports carries `:certainty` and
   `:looked` the certainty of the zone over the nodes, `{:firm n :moved n :loose
   n :none n}` (principle 7)."
  [vd cert]
  (-> vd
      (update :looked assoc :certainty (support/zone cert (map :id (:nodes vd))))
      (update :nodes (fn [nodes]
                       (mapv (fn [n] (cond-> n (get cert (:id n)) (assoc :certainty (get cert (:id n)))))
                             nodes)))))

(def ^:private catalog
  [{:name "anchors"
    :signature "(anchors) | (anchors {:path p :since commit})"
    :category "anchors"
    :read-only true
    :doc "Resolve all declared and reader anchors against workspace files (optionally filtered by :path or diffed against :since). A row whose proposition another one :replaces (reanchor!) carries :replaced true."
    :example "(anchors {:path \"src/kimun/kernel/graph/db.cljc\"})"}
   {:name "view-data"
    :signature "(view-data spec) | (view-data name)"
    :category "views"
    :read-only true
    :doc "Subgraph of a view: spec {:focus ref :depth n :direction :out|:in|:both}, {:query datalog} or {:hierarchy prefix}, with optional :relations, :types and :limit (default 200); or the name of a (def-view ...). Returns {:spec :nodes :edges :groups :truncated} (+ :rows for a query); each node has its :parent in the dotted hierarchy and each edge its :relation-ancestors."
    :example "(view-data {:focus \"PureNamespace\" :depth 1})"}
   {:name "certainty"
    :signature "(certainty) | (certainty ref)"
    :category "support"
    :read-only true
    :doc "How firmly each node stands on its anchors, calculated now and never stored (principle 7). The supports of a node are the at: anchors joined to it by a proposition in either direction, each :missing when it is not found now, else :changed or :resolved against the stored fingerprint: the commit of stores seen (.kimun/seen.edn), else HEAD (no comparison outside a git repository). A re-anchored support found now but different from that commit is :pending (mark it seen with stores seen, or commit). Without arguments {ref -> :firm|:moved|:loose} for every node with supports (:firm all resolved, :moved some resolved and some not, :loose none resolved); a node without supports is absent. With ref {:ref :state :supports [{:ref :status :pending?}]} plus :pending true when it is not firm only because of pending supports, or nil when it has no supports."
    :example "(certainty \"Decision\")"}
   {:name "consequences"
    :signature "(consequences) | (consequences ref)"
    :category "support"
    :read-only true
    :doc "Where a change goes: from every node whose certainty is not :firm, the nodes with a path from it over the propositions that are not anchor relations (both directions, breadth first, no repeats): [{:from ref :state :reaches [refs]}]. With ref, only from that node (empty when it is firm or has no supports)."
    :example "(consequences)"}])

(defn- fns
  "The functions of the `support` group over the session context."
  [{:keys [root session-box cache-opts]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        file-exists? (fn [p]
                       (boolean (err/rescue-any (fn [_] false)
                                            (:abs (authoring/safe-project-path root p {:must-exist? true})))))
        support-input #(project/support-input root cache-opts)
        anchors-fn (fn
                     ([] (let [{:keys [propositions]} (project/read-all-propositions root cache-opts)]
                           (project/mark-replaced propositions (declared-anchors/states host/host propositions {:read-now read-now :languages languages/default}))))
                     ([opts]
                      (let [{:keys [path since]} opts
                            {:keys [propositions]} (project/read-all-propositions root cache-opts)
                            sha (when (and (string? since) (not (str/blank? since)))
                                  (git/resolve-commit root since))
                            changed (when sha
                                      (-> (into #{} (mapcat (juxt :path :from))
                                                (remove nil? (git/changed-since root sha [".kimun"])))
                                          (disj nil)))
                            rows (project/mark-replaced propositions
                                                (declared-anchors/states host/host propositions
                                                                         {:read-now read-now
                                                                          :languages languages/default
                                                                          :read-then (when sha #(git/show root sha %))
                                                                          :changed changed}))]
                        (if (and (string? path) (not (str/blank? path)))
                          (let [norm (authoring/normalize-rel-path path)]
                            (filterv #(= norm (authoring/normalize-rel-path (get-in % [:anchor :path]))) rows))
                          rows))))]
      {'anchors anchors-fn

       'view-data
       (fn [x]
         (with-certainty (views/view-data (current-db) x {:exists? file-exists?
                                                   :query-fn (session/query-fn @session-box)})
           (support/certainty (second (support-input)))))

       'certainty
       (fn
         ([] (support/certainty (second (support-input))))
         ([node] (support/certainty (second (support-input)) node)))

       'consequences
       (fn
         ([] (apply support/consequences (support-input)))
         ([node] (let [[ps rows] (support-input)] (support/consequences ps rows node))))}))

(def group
  "The `support` functions of the SDK: `{:name :catalog :fns}`."
  {:name "support"
   :catalog catalog
   :fns fns})
