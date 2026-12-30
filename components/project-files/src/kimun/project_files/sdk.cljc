(ns kimun.project-files.sdk
  "SDK functions over the files of the project: listing, search, reading and structure."
  (:require [clojure.string :as str]
            [kimun.ast-compact.interface :as ast-compact]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.host.interface :as host]
            [kimun.proposition.interface :as props]
            [kimun.project-files.interface.project-files :as sdk-files]))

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
    :doc "Search project file contents (pure Clojure; no rg/grep subprocess): pattern is a regex unless :literal true, :glob one or more include globs in kimun's glob syntax, :ignore-case, :context N lines before/after, :limit N matches. Honors git ignore (tracked + untracked non-ignored, as list-files) and skips binary files. Answers {:matches [{:path :line :column :text :before [..] :after [..]}] :files-searched n :truncated bool} in path,line order; :truncated true when :limit cut matches, plus the scope it searched under: :root, the :globs applied, :sources (the declared :sources folders that exist, {name path}), :skipped {:by-glob n :binary m}, and :git-ignored :not-searched (git-ignored files are not looked at, not counted). A bad regex or bad option is :cli/usage. Read-only."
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
    :example "(cluster-structures \"docs/**/*.md\")"}])

(defn- fns
  "The functions of the `files` group over the session context."
  [{:keys [root]}]
  (let [read-now (sdk-files/project-reader root)
        repo-files #(sdk-files/repo-file-list root)]
      {'list-files
       (fn
         ([] (sdk-files/repo-file-list root))
         ([pattern]
          (props/members (str pattern) (sdk-files/repo-file-list root))))

       'grep
       (fn
         ([pattern] (sdk-files/grep-project root pattern {}))
         ([pattern opts] (sdk-files/grep-project root pattern (or opts {}))))

       'read-file
       (fn [rel-path]
         (let [{:keys [abs rel kind]} (authoring/safe-project-path root rel-path {:must-exist? true})
               content (slurp (str abs))
               lines (str/split-lines content)]
           {:path rel
            :kind kind
            :content content
            :line-count (if (empty? content) 0 (count lines))}))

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
