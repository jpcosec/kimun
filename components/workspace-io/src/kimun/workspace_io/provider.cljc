(ns kimun.workspace-io.provider
  "Default `kimun.ports.interface.contracts/WorkspaceIO` implementation backed by
   `workspace-io` (`files`, `grep`, `edit`, `activity`) and `kimun.projection.interface.merge`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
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

(defn git-merge3
  "Three-way text merge delegating to `git merge-file -p` when `git` is
   available; falls back to `kimun.projection.interface.merge/merge3`.
   Returns `{:text str-or-nil :conflict? bool :conflicts [...] :engine :git|:clojure}`."
  [base ours theirs]
  (let [base-s (or base "")
        ours-s (or ours "")
        theirs-s (or theirs "")
        git-bin (some-> (fs/which "git") str)]
    (if-not git-bin
      (let [res (merge-lib/merge3 base-s ours-s theirs-s)]
        (if-let [cs (seq (:conflicts res))]
          {:text nil :conflict? true :conflicts (vec cs) :engine :clojure}
          {:text (or (:merged res) "") :conflict? false :conflicts [] :engine :clojure}))
      (let [dir (fs/create-temp-dir {:prefix "kimun-merge3-"})
            f-ours (str (fs/path dir "ours"))
            f-base (str (fs/path dir "base"))
            f-theirs (str (fs/path dir "theirs"))]
        (try
          (spit f-ours ours-s)
          (spit f-base base-s)
          (spit f-theirs theirs-s)
          (let [r @(process/process {:out :string :err :string :continue true}
                                    git-bin "merge-file" "-p" "--quiet" f-ours f-base f-theirs)]
            (cond
              (zero? (:exit r))
              {:text (:out r) :conflict? false :conflicts [] :engine :git}

              (pos? (:exit r))
              (let [fallback (merge-lib/merge3 base-s ours-s theirs-s)]
                {:text (:out r)
                 :conflict? true
                 :conflicts (vec (or (:conflicts fallback) [{:count (:exit r)}]))
                 :engine :git})

              :else
              (let [res (merge-lib/merge3 base-s ours-s theirs-s)]
                (if-let [cs (seq (:conflicts res))]
                  {:text nil :conflict? true :conflicts (vec cs) :engine :clojure}
                  {:text (or (:merged res) "") :conflict? false :conflicts [] :engine :clojure}))))
          (finally
            (fs/delete-tree dir)))))))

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
         (select-keys (git-merge3 base ours theirs) [:text :conflict? :conflicts]))

       (io-record-write! [_ writes opts]
         (activity/record-write! root-str writes (merge default-opts opts)))

       (io-revert! [_ selector opts]
         (activity/revert! root-str selector (merge default-opts opts)))))))
