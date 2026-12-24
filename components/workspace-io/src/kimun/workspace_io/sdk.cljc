(ns kimun.workspace-io.sdk
  "SDK functions over the files of the project: listing, search, reading, reload, activities and structure."
  (:require [clojure.string :as str]
            [kimun.analysis.interface.ast-compact :as ast-compact]
            [kimun.base.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.proposition.interface :as props]
            [kimun.session.interface.session :as session]
            [kimun.workspace-io.interface.activity :as activity]
            [kimun.workspace-io.interface.files :as sdk-files]
            [kimun.workspace-io.interface.grep :as sdk-grep]))

(def ^:private catalog
  [{:name "list-files"
    :signature "(list-files) | (list-files pattern)"
    :category "files"
    :read-only true
    :doc "List project files relative to root (git-tracked + untracked), optionally filtered by glob pattern."
    :example "(list-files \"src/**/*.cljc\")"}
   {:name "grep"
    :signature "(grep pattern) | (grep pattern {:literal bool :ignore-case bool :glob glob-or-globs :context n :limit n})"
    :category "files"
    :read-only true
    :doc "Search project file contents (pure Clojure; no rg/grep subprocess): pattern is a regex unless :literal true, :glob one or more include globs in kimun's glob syntax, :ignore-case, :context N lines before/after, :limit N matches. Honors git ignore (tracked + untracked non-ignored, as list-files) and skips binary files. Answers {:matches [{:path :line :column :text :before [..] :after [..]}] :files-searched n :truncated bool} in path,line order; :truncated true when :limit cut matches. A bad regex or bad option is :cli/usage. Read-only."
    :example "(grep \"declare\" {:glob \"kimun/**/*.clj\" :limit 10})"}
   {:name "read-file"
    :signature "(read-file path)"
    :category "files"
    :read-only true
    :doc "Safely read a project file as {:path :kind :content :line-count}."
    :example "(read-file \"README.md\")"}
   {:name "compact-ast"
    :signature "(compact-ast path) | (compact-ast path {:min-run n})"
    :category "ast"
    :read-only true
    :doc "Prune ungoverned body lines and collapse homogeneous runs for a project file."
    :example "(compact-ast \"src/kimun/kernel/graph/db.cljc\")"}
   {:name "infer-structure"
    :signature "(infer-structure path)"
    :category "ast"
    :read-only true
    :doc "Infer format, frontmatter keys, heading skeleton, and signature hash for path."
    :example "(infer-structure \"README.md\")"}
   {:name "cluster-structures"
    :signature "(cluster-structures pattern)"
    :category "ast"
    :read-only true
    :doc "Cluster files matching glob pattern by inferred structural signature hash."
    :example "(cluster-structures \"docs/**/*.md\")"}
   {:name "activities"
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
  "The functions of the `files` group over the session context."
  [{:keys [root session-box allow-writes? reload-fn]}]
  (let [reload-fn (activity/mirrored-reload root session-box reload-fn)
        ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        repo-files #(sdk-files/repo-file-list root)]
      {'list-files
       (fn
         ([] (sdk-files/repo-file-list root))
         ([pattern]
          (props/members (str pattern) (sdk-files/repo-file-list root))))

       'grep
       (fn
         ([pattern] (sdk-grep/grep-project root pattern {}))
         ([pattern opts] (sdk-grep/grep-project root pattern (or opts {}))))

       'read-file
       (fn [rel-path]
         (let [{:keys [abs rel kind]} (authoring/safe-project-path root rel-path {:must-exist? true})
               content (slurp (str abs))
               lines (str/split-lines content)]
           {:path rel
            :kind kind
            :content content
            :line-count (if (empty? content) 0 (count lines))}))

       'reload!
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
       (fn [id] (activity/activity root id))

       'compact-ast
       (fn
         ([rel-path]
          (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})]
            (ast-compact/compact-ast host/host rel (slurp (str abs)))))
         ([rel-path opts]
          (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})
                text (or (:text opts) (slurp (str abs)))]
            (ast-compact/compact-ast host/host rel text opts))))

       'infer-structure
       (fn [rel-path]
         (let [{:keys [abs rel]} (authoring/safe-project-path root rel-path {:must-exist? true})]
           (ast-compact/infer-structure host/host rel (slurp (str abs)))))

       'cluster-structures
       (fn [pattern]
         (let [paths (props/members (str pattern) (repo-files))
               items (keep (fn [rel]
                             (when-let [t (read-now rel)]
                               {:path rel :text t}))
                           paths)]
           (ast-compact/cluster-structures host/host items)))}))

(def group
  "The `files` functions of the SDK: `{:name :catalog :fns}`."
  {:name "files"
   :catalog catalog
   :fns fns})
