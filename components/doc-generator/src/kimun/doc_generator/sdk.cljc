(ns kimun.doc-generator.sdk
  "SDK functions of the generated files: preview, generate and write back."
  (:require [kimun.kernel.interface.err :as err]
            [kimun.declaration.interface :as declare]
            [kimun.doc-generator.interface.doc-generator :as generate]
            [kimun.host.interface :as host]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.source-reading.interface.project :as project]
            [kimun.project-files.interface.project-files :as sdk-files]))

(def ^:private catalog
  [{:name "preview"
    :signature "(preview) | (preview paths)"
    :category "generate"
    :read-only true
    :doc "Render (generated ...) recipes in memory without touching disk."
    :example "(preview)"}
   {:name "generate!"
    :signature "(generate!) | (generate! {:check true})"
    :category "generate"
    :read-only false
    :doc "Run (generated ...) writers (or check diffs when {:check true})."
    :example "(generate! {:check true})"}
   {:name "reversibility"
    :signature "(reversibility preview-entry)"
    :category "generate"
    :read-only true
    :doc "Check whether a `(preview)` entry satisfies the reversible-projection subset (all blocks carrying distinct `:resolved` `:origin` refs and `:lost = 0`)."
    :example "(reversibility (first (preview)))"}
   {:name "writeback-plan"
    :signature "(writeback-plan preview-entry edited-blocks)"
    :category "generate"
    :read-only true
    :doc "Purely map edited blocks of a reversible `preview` entry back to source line patches, or return `{:ok? false :uninvertible [...]}` without touching disk."
    :example "(writeback-plan (first (preview)) [{:id \"b-0\" :text \"updated\"}])"}])

(defn- fns
  "The functions of the `generate` group over the session context."
  [{:keys [root session-box allow-writes? cache-opts]}]
  (let [ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        read-now (sdk-files/project-reader root)
        run-generate! (fn [check]
                        (when-not check (ensure-writable! "generate!"))
                        (let [{:keys [recipes propositions paths]} (project/read-all-propositions root cache-opts)
                              ask-ctx {:propositions propositions :paths paths :read-now read-now}
                              _ (doseq [r recipes]
                                  (when-let [why (generate/forbidden (:path r))]
                                    (err/raise :declare/bad-generated why {:path (:path r)})))
                              texts (generate/run host/host recipes ask-ctx {})]
                          (if check
                            (mapv (fn [{:keys [path text]}]
                                    (let [old (read-now path)]
                                      {:path path
                                       :status (cond (nil? old) :missing (= old text) :same :else :differs)}))
                                  texts)
                            (if (seq texts)
                              (:files (writer/guarded-save-many! @session-box nil root
                                                          (mapv (fn [{:keys [path text]}]
                                                                  {:path path :content text})
                                                                texts)
                                                          {:actor "kimun/generate" :op :generate!}))
                              []))))]
      {'preview
       (fn
         ([] (let [{:keys [recipes propositions paths]} (project/read-all-propositions root)
                   ask-ctx {:propositions propositions :paths paths :read-now read-now}]
               (generate/preview host/host recipes ask-ctx {})))
         ([paths-arg]
          (let [{:keys [recipes propositions paths]} (project/read-all-propositions root)
                req (if (string? paths-arg) [paths-arg] (vec paths-arg))
                ask-ctx {:propositions propositions :paths paths :read-now read-now}]
            (generate/preview host/host recipes ask-ctx {:paths req}))))

       'generate!
       (fn
         ([] (run-generate! false))
         ([{:keys [check]}] (run-generate! check)))

       'reversibility
       (fn [preview-entry]
         (generate/reversibility preview-entry))

       'writeback-plan
       (fn [preview-entry edited-blocks]
         (generate/writeback-plan read-now preview-entry edited-blocks))}))

(def group
  "The `generate` functions of the SDK: `{:name :catalog :fns}`."
  {:name "generate"
   :catalog catalog
   :fns fns})
