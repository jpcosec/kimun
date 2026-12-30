(ns kimun.proposition.core
  "Asking the propositions of declaration files (docs/v2/drafts/diseno-evaluar.md
   §9, cut 3b): to ask is to walk relations (nucleus 1.1). Pure: it receives the
   propositions that `kimun.declaration.core` produces (of one or several files)
   and, where needed, the list of the project's file paths, and returns data;
   it touches no disk and no git.

   It never interprets the NAME of a relation: `isa`, `anchors` and the rest are
   names each project defines, and nothing here knows which one is \"the class
   one\". Relations come back as written (`:r`, an opaque string).

   Hierarchy of terms: the dots of a name are hierarchy, `UI.view.dashboard` is
   also `UI.view` and `UI`. A node is one of the tagged forms of the evaluator:
   `{:term s}`, `{:proposition id}`, `{:anchor {:path :locator}}`, `{:files
   pattern}`, `{:generated {:path p}}` or a scalar literal."
  (:require [clojure.string :as str]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.include.interface :as include]
            [kimun.kernel.interface.err :as err]))

;; THE ID OF A STATEMENT, WHOLE OR SHORTENED. An id is 64 characters and the answers in
;; text show the first twelve. Every form and command that takes the id of a statement
;; reads it with `whole-id`, so the shortened id an answer shows names the same statement
;; wherever it is given, and a statement that was said is never answered as unknown
;; because its id came shortened.

(def shortest-id
  "The fewest characters of the start of an id that name a statement."
  6)

(defn whole-id
  "The whole id of the statement `given` names: an id, or the start of one (`shortest-id`
   characters or more). `now` are the ids of the statements held now and `past`, when
   given, answers the ids that start with a prefix among the statements the publications
   said (the ones no longer said too; nil when there is no database to ask). `given`
   itself when it is a whole id, when it is one of `now`, or when no id starts with it:
   then nobody said a statement by that name. The start of exactly one id is that id; of
   several, `proposition/ambiguous` with them under `:ids`. Fewer than `shortest-id`
   characters that are not an id of `now` name nothing: `proposition/short-id`. `past` is
   only asked for a start."
  ([given now] (whole-id given now nil))
  ([given now past]
   (let [given (str/trim (str given))
         now (map str now)]
     (cond
       (or (re-matches #"[0-9a-f]{64}" given) (some #(= given %) now))
       given

       (< (count given) shortest-id)
       (err/raise :proposition/short-id
                  (str "`" given "` is too short to name a statement: give its id whole (64 characters), or "
                       shortest-id " characters or more of its start, as the answers in text show it")
                  {:given given :shortest shortest-id})

       :else
       (let [hits (vec (sort (distinct (concat (filter #(str/starts-with? % given) now)
                                               (map str (when past (past given)))))))]
         (case (count hits)
           0 given
           1 (first hits)
           (let [cut (max 20 (+ 8 (count given)))]
             (err/raise :proposition/ambiguous
                        (str "`" given "` is the start of the id of " (count hits) " statements: "
                             (str/join ", " (map #(subs % 0 (min cut (count %))) (take 8 hits)))
                             (when (< 8 (count hits)) ", …") "; give more of it")
                        {:given given :ids hits}))))))))

(defn whole-ref
  "The reference `node` with the id of its statement whole (`whole-id`) when it is a
   `prop:` reference; any other reference, and anything that is not a string, as it is."
  ([node now] (whole-ref node now nil))
  ([node now past]
   (if (and (string? node) (str/starts-with? node "prop:"))
     (str "prop:" (whole-id (subs node 5) now past))
     node)))

(defn ancestors-of
  "The ancestors of term `t` by dots, nearest first: `UI.view.dashboard` →
   `[\"UI.view\" \"UI\"]`. A name without dots, or whose pieces are empty
   (`a..b`, a leading or trailing dot), has none beyond the non-empty prefixes."
  [t]
  (hierarchy/ancestors hierarchy/empty-index (str t)))

(defn- term-of [node] (when (and (map? node) (contains? node :term)) (:term node)))

(defn- sides
  "`[[side node]…]` of a proposition."
  [p] [[:a (:a p)] [:b (:b p)]])

(defn terms
  "Every term written in `props`, sorted by name:
   `[{:term s :count n :ancestors [s…] :implicit bool}]`. `:count` is how many
   propositions name the term (once each, however many sides) and `:ancestors`
   its dotted ancestors, nearest first. An ancestor nobody wrote is listed too,
   with `:count` 0 and `:implicit true`; one somebody wrote is `:implicit false`."
  [props]
  (let [written (frequencies (mapcat (fn [p] (distinct (keep (comp term-of second) (sides p)))) props))
        all (into (set (keys written)) (mapcat ancestors-of) (keys written))]
    (vec (for [t (sort all)]
           {:term t :count (get written t 0) :ancestors (ancestors-of t)
            :implicit (not (contains? written t))}))))

(defn- matches-term?
  "Whether the term `t` is `target`, or (unless `exact`) a descendant of it."
  [target exact t]
  (hierarchy/descends? hierarchy/empty-index target (boolean exact) t))

(defn- about-proposition
  "Queries `props` for proposition `prop-id` and all propositions referencing it."
  [props prop-id]
  (let [record (first (filter #(= prop-id (:id %)) props))
        refs (vec (for [p props
                        [side node] (sides p)
                        :when (and (map? node) (= prop-id (:proposition node)))]
                    {:via :proposition
                     :proposition p
                     :side side
                     :about prop-id
                     :other (if (= side :a) (:b p) (:a p))}))]
    {:proposition prop-id
     :levels 1
     :proposition-record record
     :target-proposition record
     :results refs}))

(defn about
  "What is known of the term `target` (or proposition ID via `{:proposition id}`
   or opts `:proposition`): `{:term :exact :levels 1 :results [row…]}`.
   A row is `{:via :term :proposition p :side :a|:b :matched t :other node}`: the
   proposition names a term that is `target` or, unless `:exact true`, a more
   specific one (`UI.view` includes `UI.view.dashboard`); `:side` is where it
   appears, `:matched` the term as written and `:other` what is on the opposite
   side. A proposition naming the term on both sides gives one row per side.
   After those come the rows `{:via :proposition :proposition p :side :a|:b
   :about id :other node}`: the propositions that have, as a term, a proposition
   already in the result (`:about` is its id). ONE level only (`:levels 1`):
   propositions about those are not followed. A proposition already in the
   result by its terms is not repeated."
  ([props target] (about props target {}))
  ([props target {:keys [exact proposition]}]
   (if-let [prop-id (cond
                      (and (map? target) (contains? target :proposition)) (str (:proposition target))
                      (string? proposition) proposition
                      (true? proposition) (str target)
                      :else nil)]
     (about-proposition props prop-id)
     (let [target (str target)
           direct (vec (for [p props
                             [side node] (sides p)
                             :let [t (term-of node)]
                             :when (and t (matches-term? target (boolean exact) t))]
                         {:via :term :proposition p :side side :matched t
                          :other (if (= side :a) (:b p) (:a p))}))
           ids (set (map (comp :id :proposition) direct))
           via (vec (for [p props
                          :when (not (contains? ids (:id p)))
                          [side node] (sides p)
                          :let [id (when (map? node) (:proposition node))]
                          :when (contains? ids id)]
                      {:via :proposition :proposition p :side side :about id
                       :other (if (= side :a) (:b p) (:a p))}))]
       {:term target :exact (boolean exact) :levels 1 :results (into direct via)}))))

(defn- clean-path [p] (str/replace (include/normalize-path p) #"^(\./)+" ""))

(defn about-path
  "What is known of the file `path` (relative to the project, never opened):
   `{:path p :results [row…]}`. A row is `{:via :anchor :proposition p :side
   :other node}` when the proposition has an `(at …)` anchor whose `:path` is
   `path` (`:locator` says where inside it), or `{:via :files :pattern s
   :proposition p :side :other node}` when it has a `(files pattern)` node whose
   pattern matches `path` (`*` stays inside a segment, `**` crosses them), or
   `{:via :generated :proposition p :side :other node}` when it has a `{:generated {:path
   path}}` node (a file materialized from the propositions, `diseno-generar.md`), or
   `{:via :term :proposition p :side :matched t :other node}` when it names a term (or writes a
   text) that is `path` itself. After those,
   the rows `{:via :source :proposition p}` of the propositions a reader read FROM that file (its
   `:sources`, `diseno-leer.md`; those not listed above): they say what the file says, not what is known about it. `:other`
   is what is on the opposite side: so \"of which classes is this file?\" is answered
   without anything declared per file. Several patterns reaching the same file give
   several rows."
  [props path]
  (let [path (clean-path path)
        named (vec (for [p props
                         [side node] (sides p)
                         :let [other (if (= side :a) (:b p) (:a p))
                               a (when (map? node) (:anchor node))
                               pat (when (map? node) (:files node))
                               g (when (map? node) (:generated node))
                               t (if (string? node) node (term-of node))]
                         row [(when (and a (= path (clean-path (:path a))))
                                {:via :anchor :proposition p :side side :locator (:locator a) :other other})
                              (when (and g (= path (clean-path (:path g))))
                                {:via :generated :proposition p :side side :other other})
                              (when (and (string? pat) (re-matches (include/compile-glob (clean-path pat)) path))
                                {:via :files :pattern pat :proposition p :side side :other other})
                              (when (and t (= path (clean-path t)))
                                {:via :term :proposition p :side side :matched t :other other})]
                         :when row]
                     row))
        ;; a proposition that reaches the file as a file is not also told as naming it
        reached (into #{} (comp (remove #(= :term (:via %))) (map (comp :id :proposition))) named)
        named (into [] (remove #(and (= :term (:via %)) (reached (:id (:proposition %))))) named)
        ids (into #{} (map (comp :id :proposition)) named)]
    {:path path
     :results (into named
                    (for [p props
                          :when (and (not (contains? ids (:id p)))
                                     (some #(= path (clean-path (:path %))) (:sources p)))]
                      {:via :source :proposition p}))}))

(defn members
  "The paths of `paths` that the pattern of a `{:files pattern}` node matches, sorted
   and without repeats. The expansion is made when asked, never stored."
  [pattern paths]
  (let [rx (include/compile-glob (clean-path pattern))]
    (vec (sort (distinct (filter #(re-matches rx %) (map clean-path paths)))))))

(defn source-anchor-paths
  "The set of anchor paths of `props` (both ends of each proposition) shaped `@name/…`
   (`kimun.include.interface/source-prefixed?`): the anchors of declared read-only sources,
   which the project's git cannot compare."
  [props]
  (into #{}
        (comp (mapcat (juxt :a :b))
              (keep #(get-in % [:anchor :path]))
              (filter include/source-prefixed?))
        props))
