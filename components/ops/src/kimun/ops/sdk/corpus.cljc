(ns kimun.ops.sdk.corpus
  "Corpus operations of the Kernel SDK over the project's files: link recovery and lint, section search, text search and BM25 ranking."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.analysis.interface.search :as text-search]
            [kimun.declare.interface.authoring :as authoring]
            [kimun.declare.interface.propositions :as props]
            [kimun.links.interface.core :as links]
            [kimun.links.interface.recovery :as links-recovery]
            [kimun.ops.sdk.files :as sdk-files]))

(defn- link-lookup
  "The `kimun.lib.links.resolver` lookup over the project files `files`: a
   target (its `#Section` dropped) names the files whose name without
   extension it is (`:store`, the files kimun sees through git), else the
   file at that path next to the linking document or from the root (`:path`)."
  [files]
  (let [present (set files)
        by-stem (group-by links-recovery/stem files)]
    (fn [{:keys [target from]}]
      (let [base (first (str/split (str target) #"#" 2))
            near (when from
                   (some-> (fs/parent from) (fs/path base) fs/normalize str
                           authoring/normalize-rel-path))]
        (concat (map (fn [p] {:path p :source :store}) (get by-stem base))
                (for [p (distinct (remove nil? [near (authoring/normalize-rel-path base)]))
                      :when (contains? present p)]
                  {:path p :source :path}))))))

(defn- recover-links
  "`kimun.lib.links.core/recover-links` of project file `path` over `files`."
  [root read-now files path {:keys [depth]}]
  (let [rel (authoring/normalize-rel-path (str path))]
    (authoring/safe-project-path root rel {:must-exist? true})
    (links/recover-links rel {:lookup (link-lookup files)
                              :content #(or (read-now %) "")
                              :depth (or depth 1)})))

(defn- lint-links
  "`{:count :problems}`: one problem per unresolved link of each file of
   `files` matching glob `pattern`."
  [read-now files pattern]
  (let [lookup (link-lookup files)
        problems (vec (for [f (props/members pattern files)
                            :let [text (read-now f)]
                            :when (string? text)
                            l (:links (links/recover-links f {:lookup lookup :content #(or (read-now %) "")}))
                            :when (not (:resolved l))]
                        (cond-> {:doc f :kind "links/unresolved" :target (:target l)
                                 :reason (some-> (:reason l) name)}
                          (:predicate l) (assoc :predicate (:predicate l)))))]
    {:count (count problems) :problems problems}))

(defn lint-links-project
  "Lints unresolved `[[links]]` across project Markdown files matching `pattern`
   (default `**/*.md`) under project directory `root`."
  ([root] (lint-links-project root "**/*.md"))
  ([root pattern]
   (let [r (str root)]
     (lint-links (sdk-files/project-reader r) (sdk-files/repo-file-list r) (str pattern)))))

;; -------------------------------------- end graph analysis and text links

(defn fns
  "The `corpus` entries of the SDK map (`kimun.ops.sdk/make-sdk-fns`). `ctx` holds the
   project `:root`, `:current-db` (live db thunk), `:read-now`, `:ensure-writable!`,
   `:session-box` and `:repo-files` (project file list thunk)."
  [{:keys [root current-db read-now ensure-writable! session-box repo-files]}]
  (let [_ nil]
    {'links-recover
     (fn
       ([path] (recover-links root read-now (repo-files) path {}))
       ([path opts] (recover-links root read-now (repo-files) path (or opts {}))))

     'links-lint
     (fn
       ([] (lint-links read-now (repo-files) "**/*.md"))
       ([pattern] (lint-links read-now (repo-files) (str pattern))))

     'sections-find
     (fn
       ([query]
        (let [md-docs (keep (fn [p]
                              (when (or (str/ends-with? p ".md") (str/ends-with? p ".markdown"))
                                (when-let [t (read-now p)] {:path p :text t})))
                            (repo-files))]
          (text-search/sections-find md-docs query {})))
       ([query opts]
        (let [md-docs (keep (fn [p]
                              (when (or (str/ends-with? p ".md") (str/ends-with? p ".markdown"))
                                (when-let [t (read-now p)] {:path p :text t})))
                            (repo-files))]
          (text-search/sections-find md-docs query (or opts {})))))

     'text-search
     (fn
       ([query]
        (text-search/repo-text-search
         (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-files))
         query {}))
       ([query opts]
        (text-search/repo-text-search
         (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-files))
         query (or opts {}))))

     'corpus-rank
     (let [run-rank (fn [query opts]
                      (let [docs (keep (fn [p] (when-let [t (read-now p)] {:path p :text t})) (repo-files))
                            props (:propositions (current-db))
                            neighbors (reduce (fn [m p]
                                                (let [pa (get-in p [:a :anchor :path])
                                                      pb (get-in p [:b :anchor :path])]
                                                  (if (and pa pb (not= pa pb))
                                                    (-> m
                                                        (update pa (fnil conj #{}) pb)
                                                        (update pb (fnil conj #{}) pa))
                                                    m)))
                                              {}
                                              props)]
                        (text-search/corpus-rank docs query (assoc (or opts {}) :graph-neighbors neighbors))))]
       (fn
         ([query] (run-rank query {}))
         ([query opts] (run-rank query opts))))
     ;; ---- end graph analysis and text links
     }))
