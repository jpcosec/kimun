(ns kimun.search.core
  "Corpus operations of the Kernel SDK over the project's files: link recovery and lint, section search, text search and BM25 ranking."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.search.text :as text-search]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.proposition.interface :as props]
            [kimun.graph.interface.db :as graph-db]
            [kimun.kernel.interface.err :as err]
            [kimun.embeddings.interface :as embeddings]
            [kimun.envelope.interface :as env]
            [kimun.session.interface.session :as session]
            [kimun.links.interface.core :as links]
            [kimun.links.interface.recovery :as links-recovery]
            [kimun.include.interface :as include]
            [kimun.project-files.interface.project-files :as sdk-files]))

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

(defn- title-props
  "The `title`/`label` propositions (dcterms:title, rdfs:label and qualified
   spellings) with their text value, in order."
  [props]
  (vec (for [p props
             :when (contains? #{"title" "label"} (local-name (:r p)))
             :let [b (:b p)
                   ;; a plain string literal (dcterms/title x "text") is the common case
                   ;; (tutor_apoe, 2026-12-15); typed/lang literals and terms too
                   v (cond (string? b) b
                           (map? b) (or (:literal b) (when (contains? b :term) (:term b))))]
             :when (string? v)]
         (assoc p :_title v))))

(defn- declared-titles
  "`{term title}` from `title`/`label` propositions: the first declared wins."
  [tprops]
  (reduce (fn [m p]
            (let [a (get-in p [:a :term])]
              (if (and a (not (contains? m a)))
                (assoc m a (:_title p))
                m)))
          {} tprops))

(defn- prop-paths
  "The file paths a proposition is provenance-linked to: its `:source`, its
   `:sources`, and either side's anchor path."
  [p]
  (into #{}
        (concat [(get-in p [:source :path]) (get-in p [:a :anchor :path]) (get-in p [:b :anchor :path])]
                (map :path (:sources p)))))

(defn- resolve-title
  "The hit's title: its own declared title; else a title declared by a term
   read from the same file (provenance paths); else the title of a term it
   co-occurs with in a proposition (the id ↔ path link); else the id's last
   segment. (A file-path term and its frontmatter id are different terms:
   tutor_apoe alert, 2026-12-15.)"
  [hit-id titles by-source by-term]
  (or (get titles hit-id)
      (some (fn [p] (some #(get by-source %) (prop-paths p)))
            (get by-term hit-id))
      ;; only through an identity/membership link where the hit is the subject (a path
      ;; term isa its frontmatter id); a class must not borrow its subclass's title
      (some (fn [p]
              (when (and (= hit-id (get-in p [:a :term]))
                         (contains? #{"isa" "type" "sameAs" "exactMatch"} (local-name (:r p))))
                (get titles (get-in p [:b :term]))))
            (get by-term hit-id))
      (term-title hit-id)))

(defn- vector-scorer
  "A scorer (`(fn [query texts] {:scores …})`) over `embed`, a `(fn [texts] vectors)` of
   normalized vectors."
  [embed]
  (fn [query texts]
    (let [vecs (embed (into [query] texts))]
      (when (and (sequential? vecs) (= (count vecs) (inc (count texts))))
        (let [q (first vecs)]
          {:scores (mapv (fn [v] (reduce + 0.0 (map * q v))) (rest vecs))})))))

(defn- pending-warning
  "The warning of a search answered with BM25 because `n` texts have no embedding yet."
  [n]
  (str "ranked by bm25: " n " embeddings are still being computed; search is hybrid once they are done"))

(defn- rank-terms
  "`search-terms-in-db` without its warning: `{:hits [...] :pending n}`, `:pending` only
   when the hits are BM25 because `n` embeddings are missing."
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
        ;; imported vocabularies (vocab.*) are not the project's knowledge: out by
        ;; default (legos, 2026-12-16), in with :vocab? true or a vocab.* :class
        vocab-ok? (or (true? (:vocab? opts)) (and klass (str/starts-with? klass "vocab.")))
        kept (filterv (fn [t] (and (or (nil? klass) (in-class? t))
                                   (or vocab-ok? (not (str/starts-with? (str (:term t)) "vocab.")))))
                      all-terms)
        index (into {} (map (juxt :term identity)) kept)
        tprops (title-props props)
        titles (declared-titles tprops)
        by-source (reduce (fn [m p]
                            (reduce (fn [m path]
                                      (if (and path (not (contains? m path)))
                                        (assoc m path (:_title p))
                                        m))
                                    m (prop-paths p)))
                          {} tprops)
        docs (mapv (fn [t]
                     {:path (:term t)
                      :text (str/join " " (into [(:term t)]
                                                (concat (:ancestors t)
                                                        (map #(pr-str %) (get by-term (:term t))))))})
                   kept)
        bm25 (fn [& [limit]]
               (mapv (fn [h]
                       (let [t (get index (:path h))]
                         {:id (:path h)
                          :title (resolve-title (:path h) titles by-source by-term)
                          :score (:score h)
                          :tags (vec (:ancestors t))
                          ;; which ranker produced the score (legos records it)
                          :ranker "bm25"}))
                     (text-search/corpus-rank docs (str query) {:limit (max 1 (or limit k))})))
        ranker (keyword (or (:ranker opts) :auto))
        by-hand? (contains? #{:embedding :hybrid} ranker)
        ;; a ranker asked by hand waits for the missing vectors, the default does not
        score (when-not (= :bm25 ranker)
                (or (:score-fn opts)
                    (some-> (:embed-fn opts) vector-scorer)
                    (embeddings/scorer {:wait? by-hand?})))
        _ (when (and by-hand? (nil? score))
            (err/raise :semantic/embeddings-unavailable
                       "the embeddings adapter is not active; create it with `bb embeddings-env`"
                       {:python (embeddings/python-path)}))
        ;; optional embeddings (owner, 2026-12-16): offered and used once active; a
        ;; failing adapter falls back to BM25 (the hits then say :ranker "bm25")
        {:keys [by-embedding pending]}
        (when (and score (seq kept) (not (str/blank? (str query))))
          (let [entries (mapv (fn [t]
                                (let [title (resolve-title (:term t) titles by-source by-term)]
                                  {:t t :title title
                                   ;; the declared text about the term (descriptions, comments,
                                   ;; labels: string literals where it is the subject) counts,
                                   ;; not only its name (legos, 2026-12-16)
                                   :text (let [about (keep (fn [p]
                                                             (when (= (:term t) (get-in p [:a :term]))
                                                               (let [b (:b p)]
                                                                 (cond (string? b) b
                                                                       (and (map? b) (string? (:literal b))) (:literal b)))))
                                                           (get by-term (:term t)))
                                               s (str/join " " (concat [title (:term t)] (:ancestors t) about))]
                                           (subs s 0 (min 2000 (count s))))}))
                              kept)
                {:keys [scores pending]} (score (str query) (mapv :text entries))]
            (if (= (count scores) (count entries))
              {:by-embedding
               (->> (map (fn [e s] (assoc e :score s)) entries scores)
                    (sort-by (fn [e] [(- (:score e)) (:term (:t e))]))
                    (mapv (fn [e] {:id (:term (:t e)) :title (:title e) :score (:score e)
                                   :tags (vec (:ancestors (:t e))) :ranker "embedding"})))}
              {:pending pending})))
        ;; hybrid (default when embeddings are active): reciprocal rank fusion of the
        ;; BM25 and embedding rankings (k=60); measured on tutor_apoe's set it beats both
        fuse (fn [lex sem]
               (let [rr (fn [hits] (into {} (map-indexed (fn [i h] [(:id h) (/ 1.0 (+ 61 i))]) hits)))
                     a (rr lex) b (rr sem)
                     by-id (merge (into {} (map (juxt :id identity) sem)) (into {} (map (juxt :id identity) lex)))]
                 (->> (keys by-id)
                      (map (fn [id] (assoc (get by-id id) :score (+ (get a id 0.0) (get b id 0.0)) :ranker "hybrid")))
                      (sort-by (fn [h] [(- (:score h)) (:id h)]))
                      (take (max 1 k))
                      vec)))]
    (cond-> {:hits (cond
                     (nil? by-embedding) (bm25)
                     (= :embedding ranker) (vec (take (max 1 k) by-embedding))
                     :else (fuse (bm25 (count kept)) by-embedding))}
      pending (assoc :pending pending))))

(defn search-terms-in-db
  "Ranked lexical search over the graph's terms (K6): every term of `db`
   becomes a BM25 document (its id, its ancestors, and the propositions that
   mention it), so `corpus-rank` ranks terms, not files. Options: `:k` (10),
   `:class` (keep terms that are the class, descend from it by
   `rdfs:subClassOf`/dotted ancestors, or are instances of it or of a
   descendant — membership by `isa`/`rdf:type`). Answers
   `[{:id :title :score :tags}]` in rank order, `:title` the declared
   title/label when there is one (else the id's last segment), `:tags` the
   ancestors, `:ranker` which ranker scored it. Deterministic (ties by id).
   Terms of imported vocabularies (`vocab.*`) are left out unless `:vocab? true`
   or `:class` is itself a `vocab.*` class. Ranker (owner, 2026-12-16): when the optional embeddings adapter is active
   (`bb embeddings-env`) the default fuses the BM25 and the embedding rankings
   by reciprocal rank fusion, `:ranker \"hybrid\"` (on tutor_apoe's question
   sets: MRR 0.90/0.92 against BM25 0.89/0.77 and embeddings alone 0.78/0.78);
   without it, or if the adapter fails, BM25 and `\"bm25\"`. While the adapter still has embeddings to
   compute, the default answers BM25 at once with a warning saying how many are
   missing, and is `\"hybrid\"` when they are done. `:ranker` `:bm25`,
   `:embedding` (cosine only) or `:hybrid` forces one: the last two raise
   `semantic/embeddings-unavailable` when inactive and wait for the missing
   embeddings (BM25 and the warning if they are not done in time). `:embed-fn`
   injects an embedder (`(fn [texts] vectors)`), `:score-fn` a scorer
   (`(fn [query texts] {:scores …} | {:pending n})`)."
  [db query opts]
  (let [{:keys [hits pending]} (rank-terms db query opts)]
    (when pending (env/notice! (pending-warning pending)))
    hits))

(defn- id-matches?
  "True when hit id `hit` names expected id `e`: equal, or `e` is its last
   segment after `/` (a context-qualified term)."
  [hit e]
  (let [h (str hit) e (str e)]
    (or (= h e) (str/ends-with? h (str "/" e)))))

(defn- term-tags
  "Every term or string a proposition about `t` points to, plus its ancestors:
   what a `topic:*` style expected tag is matched against."
  [by-term hit]
  (into (set (:tags hit))
        (keep (fn [p] (let [b (:b p)]
                        (cond (string? b) b
                              (map? b) (or (:term b) (:literal b))))))
        (get by-term (:id hit))))

(defn search-terms-in-session
  "`search-terms-in-db` over the live db of `sess` (a session from
   `kimun.session.interface.session` or `kimun.project-session.core`):
   `[{:id :title :score :tags :ranker}]`."
  [sess query opts]
  (search-terms-in-db (:db (session/snapshot sess)) query opts))

(defn resolve-symbol-in-db
  "Resolves the symbol `s` (a string) against the graph of `db`, the cascade of
   docs/v2/drafts/diseno-evaluador-anclado.md §3.1, never choosing among candidates:
   a term or relation named exactly `s` (or whose local name, after the last `/`, is
   `s` in exactly one context) is `{:status :resolved :term t :via :name}`; else a
   declared title/label (`dcterms:title`, `rdfs:label`, `skos:altLabel`…, the ones
   search titles read) equal to `s` (case-insensitive) naming one term is
   `{:status :resolved :term t :via :label}`; several candidates at either step are
   `{:status :ambiguous :candidates [...]}`; none is `{:status :missing :symbol s
   :suggestions [...]}`, the suggestions being the first `search-terms` hits, which
   resolution never uses."
  [db s]
  (let [s (str s)
        names (into (set (map :term (graph-db/terms db))) (keys (:relations db)))
        exact (if (contains? names s) [s] (vec (sort (filter #(= s (local-name %)) names))))
        lower (str/lower-case s)
        by-label (->> (declared-titles (title-props (:propositions db)))
                      (keep (fn [[term title]] (when (= lower (str/lower-case (str title))) term)))
                      distinct sort vec)]
    (cond
      (= 1 (count exact)) {:status :resolved :symbol s :term (first exact) :via :name}
      (< 1 (count exact)) {:status :ambiguous :symbol s :candidates exact}
      (= 1 (count by-label)) {:status :resolved :symbol s :term (first by-label) :via :label}
      (< 1 (count by-label)) {:status :ambiguous :symbol s :candidates by-label}
      :else {:status :missing :symbol s
             :suggestions (mapv :id (search-terms-in-db db s {:k 3 :ranker :bm25}))})))

(defn search-eval-in-db
  "Evaluates `search-terms-in-db` against a question set (tutor_apoe, 2026-12-15):
   `questions` `[{:id :question :expected_atom_ids [...] :expected_tags [...]}]`
   (string or keyword keys). For each question the ranked hits (depth
   `:depth`, default 20) give `:rank` (1-based position of the first expected
   id, nil when absent) and `:top` (the top `:k` ids). Questions with no
   expected ids are out of coverage: they report their `:max-score` (should be
   low) and do not count. Every question is ranked alike, `:ranker` saying how: when
   embeddings are still being computed (`:pending` n, with a warning) or the adapter
   fails halfway, the whole set is ranked by BM25. Aggregate `{:n :hit-at-1 :hit-at-k :mrr :tag-hit-at-k :k}`;
   `:tag-hit-at-k` over the questions that name expected tags. Options also
   pass `:class` to the search. Deterministic, like the search."
  [db questions opts]
  (let [opts (or opts {})
        k (long (or (:k opts) 5))
        depth (max k (long (or (:depth opts) 20)))
        by-term (propositions-by-term (:propositions db))
        g (fn [q key] (or (get q key) (get q (name key))))
        questions (vec questions)
        search-all (fn [ranker]
                     (let [o (cond-> (assoc (select-keys opts [:class :embed-fn :score-fn]) :k depth)
                               ranker (assoc :ranker ranker))]
                       (mapv #(rank-terms db (str (g % :question)) o) questions)))
        ranked (search-all (:ranker opts))
        rankers-of (fn [rs] (set (keep #(:ranker (first (:hits %))) rs)))
        mixed? (< 1 (count (rankers-of ranked)))
        pending (reduce max 0 (keep :pending ranked))
        ranked (if mixed? (search-all :bm25) ranked)
        _ (cond
            (pos? pending) (env/notice! (pending-warning pending))
            mixed? (env/notice! "ranked by bm25: the embeddings adapter failed on some questions"))
        rows (vec (for [[q {:keys [hits]}] (map vector questions ranked)
                        :let [expected (vec (g q :expected_atom_ids))
                              tags (vec (g q :expected_tags))
                              rank (some (fn [[i h]] (when (some #(id-matches? (:id h) %) expected) (inc i)))
                                         (map-indexed vector hits))
                              topk (take k hits)]]
                    (cond-> {:id (str (g q :id))
                             :top (mapv :id topk)
                             :covered? (boolean (seq expected))}
                      (seq expected) (assoc :rank rank)
                      (empty? expected) (assoc :max-score (or (:score (first hits)) 0.0))
                      (seq tags) (assoc :tag-hit? (boolean (some (fn [h] (some (term-tags by-term h) tags)) topk))))))
        covered (filterv :covered? rows)
        n (count covered)
        ratio (fn [pred] (if (pos? n) (double (/ (count (filter pred covered)) n)) 0.0))
        tagged (filterv #(contains? % :tag-hit?) covered)]
    (cond->
     {:k k
      :ranker (first (rankers-of ranked))
      :aggregate {:n n
                 :hit-at-1 (ratio #(= 1 (:rank %)))
                 :hit-at-k (ratio #(and (:rank %) (<= (:rank %) k)))
                 :mrr (if (pos? n) (/ (reduce + (map #(if (:rank %) (/ 1.0 (:rank %)) 0.0) covered)) n) 0.0)
                 :tag-hit-at-k (if (seq tagged)
                              (double (/ (count (filter :tag-hit? tagged)) (count tagged)))
                              nil)}
      :questions (mapv #(dissoc % :covered?) covered)
      :out-of-coverage (mapv #(select-keys % [:id :max-score :top]) (remove :covered? rows))}
      (pos? pending) (assoc :pending pending))))

(defn- link-lookup
  "The `kimun.links.resolver` lookup over the project files `files`: a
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
  "`kimun.links.core/recover-links` of project file `path` over `files`."
  [root read-now files path {:keys [depth]}]
  (let [rel (authoring/normalize-rel-path (str path))]
    (authoring/safe-project-path root rel {:must-exist? true})
    (links/recover-links rel {:lookup (link-lookup files)
                              :content #(or (read-now %) "")
                              :depth (or depth 1)})))

(defn- lint-links
  "`{:count :problems :excluded n}`: one problem per unresolved link of each file of
   `files` matching glob `pattern`, leaving out the files a `:exclude` glob of the
   project's kimun.include.edn claims; `n` is how many were left out by that."
  [root read-now files pattern]
  (let [lookup (link-lookup files)
        exclude-rx (mapv include/compile-glob (include/exclude-globs root))
        excluded? (fn [p] (boolean (some #(re-matches % p) exclude-rx)))
        members (props/members pattern files)
        problems (vec (for [f members
                            :when (not (excluded? f))
                            :let [text (read-now f)]
                            :when (string? text)
                            l (:links (links/recover-links f {:lookup lookup :content #(or (read-now %) "")}))
                            :when (not (:resolved l))]
                        (cond-> {:doc f :kind "links/unresolved" :target (:target l)
                                 :reason (some-> (:reason l) name)}
                          (:predicate l) (assoc :predicate (:predicate l)))))]
    {:count (count problems) :problems problems
     :excluded (count (filter excluded? members))}))

(defn lint-links-project
  "Lints unresolved `[[links]]` across project Markdown files matching `pattern`
   (default `**/*.md`) under project directory `root`. Documents a `:exclude` glob of
   kimun.include.edn claims are not linted; `:excluded` says how many were left out."
  ([root] (lint-links-project root "**/*.md"))
  ([root pattern]
   (let [r (str root)]
     (lint-links r (sdk-files/project-reader r) (sdk-files/repo-file-list r) (str pattern)))))

;; -------------------------------------- end graph analysis and text links

(defn fns
  "The functions of the `corpus` group (`kimun.search.sdk`). `ctx` holds the project
   `:root`, `:current-db` (live db thunk), `:read-now` and `:repo-files` (project file
   list thunk)."
  [{:keys [root current-db read-now repo-files]}]
  (let [_ nil]
    {'links-recover
     (fn
       ([path] (recover-links root read-now (repo-files) path {}))
       ([path opts] (recover-links root read-now (repo-files) path (or opts {}))))

     'links-lint
     (fn
       ([] (lint-links root read-now (repo-files) "**/*.md"))
       ([pattern] (lint-links root read-now (repo-files) (str pattern))))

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
     'resolve-symbol
     (fn [s] (resolve-symbol-in-db (current-db) s))

     'search-eval
     (fn
       ([questions] (search-eval-in-db (current-db) questions {}))
       ([questions opts] (search-eval-in-db (current-db) questions (or opts {}))))

     'search-terms
     (fn
       ([query] (search-terms-in-db (current-db) query {}))
       ([query opts] (search-terms-in-db (current-db) query (or opts {}))))
     ;; ---- end graph analysis and text links
     }))
