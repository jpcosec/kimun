(ns kimun.search.sdk
  "SDK functions over the text of the project and the terms of the graph: links, sections,
   search and symbol resolution."
  (:require [kimun.search.core :as impl]
            [kimun.session.interface.session :as session]
            [kimun.project-files.interface.project-files :as sdk-files]))

(def ^:private catalog
  [{:name "links-recover"
    :signature "(links-recover path) | (links-recover path {:depth n})"
    :category "links"
    :read-only true
    :doc "The [[links]], ![[transclusions]] and [pred:: [[links]]] of a project Markdown file, each resolved or not (sldb documents_links_resolve / docs recover): {:root :path :links [{:target :kind :resolved :path :source :predicate :reason}] :unresolved [target ...]}. A target resolves to the project file whose name without extension it is, else to the path next to the document, else to the path from the root; a #Section suffix is ignored for resolving. With :depth > 1 resolved targets are followed."
    :example "(links-recover \"README.md\")"}
   {:name "links-lint"
    :signature "(links-lint) | (links-lint pattern)"
    :category "links"
    :read-only true
    :doc "Broken [[links]] across the project Markdown files matching pattern (default **/*.md) (sldb links_lint): {:count n :problems [{:doc :kind \"links/unresolved\" :target :reason :predicate}]}; :reason is missing or ambiguous."
    :example "(links-lint \"docs/**/*.md\")"}
   {:name "sections-find"
    :signature "(sections-find query) | (sections-find query {:limit n :path-prefix p})"
    :category "search"
    :read-only true
    :doc "Find Markdown sections matching query by phrase and normalized heading tokens across the project."
    :example "(sections-find \"Goal\")"}
   {:name "text-search"
    :signature "(text-search query) | (text-search query {:case-sensitive? bool :regex? bool :path-prefix p :limit n})"
    :category "search"
    :read-only true
    :doc "Deterministic line-level text or regex search across workspace files."
    :example "(text-search \"compact-dir!\")"}
   {:name "corpus-rank"
    :signature "(corpus-rank query) | (corpus-rank query {:limit n :path-prefix p :graph-boost x})"
    :category "search"
    :read-only true
    :doc "Rank project documents by Okapi BM25 combined with neighbor score propagation along Kernel DB graph edges."
    :example "(corpus-rank \"datalevin compact\" {:limit 10})"}
   {:name "resolve-symbol"
    :signature "(resolve-symbol \"Task\")"
    :category "search"
    :read-only true
    :doc "The anchored evaluator's symbol resolution: exact term/relation name (or unique local name), else a declared title/label; {:status :resolved :term :via} | {:status :ambiguous :candidates} | {:status :missing :suggestions} (suggestions are search-terms hits, never used to resolve)."
    :example "(resolve-symbol \"Task\")"}
   {:name "search-eval"
    :signature "(search-eval questions) | (search-eval questions {:k n :class c :depth d})"
    :category "search"
    :read-only true
    :doc "Evaluates search-terms against a question set [{:id :question :expected_atom_ids [...] :expected_tags [...]}]: per question {:id :rank :top :tag-hit?}, aggregate {:n :hit-at-1 :hit-at-k :mrr :tag-hit-at-k}; questions without expected ids are out of coverage and report :max-score. CLI: kimun search --eval FILE.yaml."
    :example "(search-eval [{:id \"q1\" :question \"qué es una acción\" :expected_atom_ids [\"atom-action\"]}] {:k 5})"}
   {:name "search-terms"
    :signature "(search-terms query) | (search-terms query {:k n :class c})"
    :category "search"
    :read-only true
    :doc "Ranked lexical search (Okapi BM25, deterministic) over the graph's terms: [{:id :title :score :tags}], :tags are the term's ancestors; :class keeps only terms that are or descend from it."
    :example "(search-terms \"datalevin store\" {:k 5 :class \"kimun.session/Engine\"})"}])

(defn- fns
  "The functions of the `corpus` group over the session context."
  [{:keys [root session-box]}]
  (impl/fns {:root root
             :read-now (sdk-files/project-reader root)
             :current-db #(session/box-db session-box)
             :repo-files #(sdk-files/repo-file-list root)}))

(def group
  "The `corpus` functions of the SDK: `{:name :catalog :fns}`."
  {:name "corpus"
   :catalog catalog
   :fns fns})
