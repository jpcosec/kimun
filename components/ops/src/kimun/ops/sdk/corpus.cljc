(ns kimun.ops.sdk.corpus
  "Corpus operations of the Kernel SDK over the project's files: link recovery and lint, section search, text search and BM25 ranking."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.analysis.interface.search :as text-search]
            [kimun.declare.interface.authoring :as authoring]
            [kimun.declare.interface.propositions :as props]
            [kimun.graph.interface.db :as graph-db]
            [kimun.links.interface.core :as links]
            [kimun.links.interface.recovery :as links-recovery]
            [kimun.ops.sdk.files :as sdk-files]))

(defn- term-title
  "The display title of a term: its last dotted/slashed segment, underscores
   as spaces."
  [t]
  (let [seg (last (str/split (str t) #"[./]"))]
    (if (str/blank? seg) (str t) (str/replace seg "_" " "))))

(defn- propositions-by-term
  "`{term [proposition …]}`: every proposition mentioning the term on either side."
  [props]
  (reduce (fn [m p]
            (reduce (fn [m side]
                      (let [n (get p side)]
                        (if (and (map? n) (contains? n :term))
                          (update m (:term n) (fnil conj []) p)
                          m)))
                    m [:a :b]))
          {} props))

(defn- local-name
  "The part of a relation name after the last `/`."
  [r]
  (last (str/split (str r) #"/")))

(defn- instance-types
  "`{term #{direct type …}}` from membership propositions: any `isa` (the
   kernel builtin, bare or context-qualified) and `rdf:type`."
  [props]
  (reduce (fn [m p]
            (let [r (str (:r p)) a (get-in p [:a :term]) b (get-in p [:b :term])]
              (if (and a b (or (= "isa" (local-name r))
                               (contains? #{"rdf/type" "vocab.rdf/type"} r)))
                (update m a (fnil conj #{}) b)
                m)))
          {} props))

(defn- declared-titles
  "`{term title}` from `title`/`label` propositions (dcterms:title, rdfs:label
   and their qualified spellings): the first declared wins."
  [props]
  (reduce (fn [m p]
            (let [a (get-in p [:a :term]) b (:b p)]
              (if (and a (contains? #{"title" "label"} (local-name (:r p)))
                       (not (contains? m a)))
                (let [v (or (:literal b) (when (and (map? b) (contains? b :term)) (:term b)))]
                  (if (string? v) (assoc m a v) m))
                m)))
          {} props))

(defn search-terms-in-db
  "Ranked lexical search over the graph's terms (K6): every term of `db`
   becomes a BM25 document (its id, its ancestors, and the propositions that
   mention it), so `corpus-rank` ranks terms, not files. Options: `:k` (10),
   `:class` (keep terms that are the class, descend from it by
   `rdfs:subClassOf`/dotted ancestors, or are instances of it or of a
   descendant — membership by `isa`/`rdf:type`). Answers
   `[{:id :title :score :tags}]` in rank order, `:title` the declared
   title/label when there is one (else the id's last segment), `:tags` the
   ancestors; deterministic (BM25 with the id as tie-break). No embeddings
   in kimun: lexical only."
  [db query opts]
  (let [opts (or opts {})
        k (try (long (or (:k opts) 10)) (catch #?(:clj Exception :cljs :default) _ 10))
        klass (when (some? (:class opts)) (str (:class opts)))
        all-terms (graph-db/terms db)
        props (:propositions db)
        by-term (propositions-by-term props)
        anc-of (into {} (map (fn [t] [(:term t) (set (:ancestors t))])) all-terms)
        types-of (instance-types props)
        in-class? (fn [t]
                    (or (= klass (:term t))
                        (contains? (anc-of (:term t) #{}) klass)
                        (boolean (some (fn [ty] (or (= klass ty)
                                                    (contains? (anc-of ty #{}) klass)))
                                       (get types-of (:term t) #{})))))
        kept (filterv (fn [t] (or (nil? klass) (in-class? t))) all-terms)
        index (into {} (map (juxt :term identity)) kept)
        titles (declared-titles props)
        docs (mapv (fn [t]
                     {:path (:term t)
                      :text (str/join " " (into [(:term t)]
                                                (concat (:ancestors t)
                                                        (map #(pr-str %) (get by-term (:term t))))))})
                   kept)]
    (mapv (fn [h]
            (let [t (get index (:path h))]
              {:id (:path h)
               :title (get titles (:path h) (term-title (:path h)))
               :score (:score h)
               :tags (vec (:ancestors t))}))
          (text-search/corpus-rank docs (str query) {:limit (max 1 k)}))))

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
     'search-terms
     (fn
       ([query] (search-terms-in-db (current-db) query {}))
       ([query opts] (search-terms-in-db (current-db) query (or opts {}))))
     ;; ---- end graph analysis and text links
     }))
