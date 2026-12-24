(ns kimun.reference.sdk
  "Resolving a reference against the live session: `resolve-ref`."
  (:require [babashka.fs :as fs]
            [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.proposition.interface :as props]
            [kimun.reference.interface.reference :as reference]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.project :as project]
            [kimun.project-files.interface.project-files :as sdk-files]))

(def ^:private catalog
  [{:name "resolve-ref"
    :signature "(resolve-ref s)"
    :category "refs"
    :read-only true
    :doc "Resolve a reference against the live session: {:ref :kind :label :origin :exists :types :views} plus :status (:resolved|:changed|:missing) for anchors and :doc for a declared view; fails with ref/unknown when it names nothing."
    :example "(resolve-ref \"PureNamespace\")"}])

(defn- fns
  "The functions of the `reference` group over the session context."
  [{:keys [root session-box cache-opts]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        vocab-overlay (atom nil)
        ref-ctx {:file? (fn [rel]
                          (fs/regular-file? (:abs (authoring/safe-project-path root rel {:must-exist? false}))))
                 :members (fn [pattern] (props/members (str pattern) (sdk-files/repo-file-list root)))
                 :generated-paths (fn [] (map :path (:recipes (project/read-all-propositions root cache-opts))))
                 :load-vocab-db (fn [prefixes]
                                  (let [vs (or @vocab-overlay
                                               (let [s (session/open {:root root})]
                                                 (reset! vocab-overlay s)
                                                 s))]
                                    (doseq [p prefixes]
                                      (session/ensure-vocab! vs p))
                                    (:db (session/snapshot vs))))
                 :anchor-state (fn [path locator]
                                 (:status (first (declared-anchors/states
                                                  host/host
                                                  [{:id "resolve-ref" :r "resolve-ref" :at {:file "resolve-ref" :line 0}
                                                    :a {:anchor {:path path :locator locator}} :b {:term "resolve-ref"}}]
                                                  {:read-now read-now :languages languages/default}))))}]
      {'resolve-ref
       (fn [x]
         (reference/resolve-reference (current-db) ref-ctx x))}))

(def group
  "The `reference` functions of the SDK: `{:name :catalog :fns}`."
  {:name "reference"
   :catalog catalog
   :fns fns})
