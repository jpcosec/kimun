(ns kimun.workspace-io.provider
  "Default `kimun.ports.interface.contracts/WorkspaceIO` implementation backed by
   `workspace-io` (`files`, `grep`, `edit`, `activity`) and `kimun.projection.interface.merge`."
  (:require [babashka.fs :as fs]
            [kimun.base.interface.err :as err]
            [kimun.declare.interface.authoring :as authoring]
            [kimun.ports.interface.contracts :as contracts]
            [kimun.ports.interface.default :as host]
            [kimun.projection.interface.merge :as merge-lib]
            [kimun.projection.interface.write :as write-seen]
            [kimun.workspace-io.activity :as activity]
            [kimun.workspace-io.edit :as edit]
            [kimun.workspace-io.files :as files]
            [kimun.workspace-io.grep :as grep]))

(defn make-workspace-io
  "Returns a `WorkspaceIO` record confined to project directory `root`."
  ([root] (make-workspace-io root {}))
  ([root default-opts]
   (let [root-str (str (fs/absolutize (or root ".")))]
     (reify contracts/WorkspaceIO
       (io-read-file [_ rel-path]
         (try
           (let [{:keys [abs rel]} (authoring/safe-project-path root-str rel-path {:must-exist? true})
                 content (slurp (str abs))]
             {:path rel
              :content content
              :content-hash (write-seen/content-hash host/host content)})
           (catch Exception _ nil)))

       (io-list-files [_ _opts]
         (files/repo-file-list root-str))

       (io-grep [_ pattern opts]
         (grep/grep-project root-str pattern (or opts {})))

       (io-apply-edits! [_ rel-path edits opts]
         (let [{:keys [abs rel]} (authoring/safe-project-path root-str rel-path {:must-exist? true})
               before-text (slurp (str abs))
               before-hash (write-seen/content-hash host/host before-text)
               expected (:expected-hash opts)]
           (when (and expected (not= expected before-hash))
             (err/raise :authoring/conflict
                        (str "file changed on disk: " rel)
                        {:path rel :expected-hash expected :actual-hash before-hash}))
           (let [res (edit/apply-edits before-text edits)
                 after-text (:text res)
                 act (activity/record-write!
                      root-str
                      [{:path rel :content after-text}]
                      (merge default-opts
                             (select-keys opts [:actor :reason :group])
                             {:op :edit-file!}))]
             (assoc res :path rel :written true :activity act))))

       (io-merge3 [_ base ours theirs]
         (let [res (merge-lib/merge3 base ours theirs)]
           (if-let [conflicts (seq (:conflicts res))]
             {:text nil :conflict? true :conflicts (vec conflicts)}
             {:text (or (:merged res) "") :conflict? false :conflicts []})))

       (io-record-write! [_ writes opts]
         (activity/record-write! root-str writes (merge default-opts opts)))

       (io-revert! [_ selector opts]
         (activity/revert! root-str selector (merge default-opts opts)))))))
