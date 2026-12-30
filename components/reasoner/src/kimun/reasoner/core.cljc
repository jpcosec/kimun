(ns kimun.reasoner.core
  "OWL RL / RDFS deductive reasoning via the semantic adapter (`owlrl`) and
   grammar-layer overlay (`vocab.rdf`, `vocab.rdfs`, `vocab.owl`, `vocab.prov`,
   `vocab.sh`). Recomputes `:calculated` facts from scratch on each `(reason)`
   call and skips any proposition explicitly marked by `(correct! ...)`."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.types :as types]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.rdf.interface.iri :as iri]
            [kimun.rdf.interface.turtle :as turtle]))

(def reasoned-context
  "The context assigned to inferred propositions produced by `owlrl`."
  "kimun.reasoned")

(def grammar-prefixes
  "Compiled vocabularies forming the always-available grammar layer."
  ["rdf" "rdfs" "owl" "prov" "sh"])

(def ^:private xsd-ns
  "XSD datatype IRI prefix."
  "http://www.w3.org/2001/XMLSchema#")

(defn- decode-double
  "Parses XSD double lexical string `lex`."
  [lex]
  (case lex
    "NaN" Double/NaN
    "INF" Double/POSITIVE_INFINITY
    "-INF" Double/NEGATIVE_INFINITY
    (try (Double/parseDouble lex)
         (catch Exception _ {:literal lex :datatype "xsd:double"}))))

(defn rdf-term->node
  "Maps an adapter RDF term `{:iri}` or `{:literal ...}` back to a normalized
   Kimun node under `iris`, or `::unmapped` when it is not a recognized Kimun
   reference (e.g. a blank node or external IRI)."
  [iris t]
  (cond
    (contains? t :iri)
    (let [r (iri/iri->ref iris (:iri t))]
      (case (:kind r)
        :term {:term (:name r)}
        :anchor {:anchor (:anchor r)}
        :files {:files (:pattern r)}
        :generated {:generated {:path (:path r)}}
        :proposition {:proposition (:id r)}
        ::unmapped))

    (contains? t :literal)
    (let [{:keys [literal datatype lang]} t]
      (cond
        (some? lang) {:literal literal :lang lang}
        (nil? datatype) literal
        (= datatype (str xsd-ns "string")) literal
        (= datatype (iri/vocab "keyword")) (keyword literal)
        (= datatype (str xsd-ns "integer")) (try (Long/parseLong literal)
                                                 (catch Exception _ {:literal literal :datatype "xsd:integer"}))
        (= datatype (str xsd-ns "double")) (decode-double literal)
        (= datatype (str xsd-ns "boolean")) (contains? #{"true" "1"} literal)
        (str/starts-with? datatype xsd-ns) {:literal literal :datatype (str "xsd:" (subs datatype (count xsd-ns)))}
        :else {:literal literal :datatype datatype}))

    :else ::unmapped))

(defn- owlrl-prop?
  "True when proposition `p` was derived by an earlier `owlrl` run."
  [p]
  (and (= :calculated (:how p))
       (string? (:by p))
       (str/starts-with? (:by p) "owlrl ")))

(defn- strip-owlrl
  "Removes prior `owlrl` propositions from `db`, returning `[filtered-db count]`."
  [db]
  (let [props (:propositions db)
        kept (into [] (remove owlrl-prop?) props)
        removed (- (count props) (count kept))]
    [(assoc db
            :propositions kept
            :prop-index (into {} (map-indexed (fn [i p] [(:id p) i]) kept)))
     removed]))

(defn- corrected-prop-ids
  "Set of proposition `:id`s targeted by any `correction` proposition in `db`."
  [db]
  (into #{}
        (for [p (:propositions db)
              :when (or (= "correction" (:r p))
                        (str/ends-with? (str (:r p)) "/correction"))
              :let [id (get-in p [:a :proposition])]
              :when (string? id)]
          id)))

(defn- relation-lookup
  "Looks up `r-str` metadata across user `db` and grammar `g-db`."
  [db g-db r-str]
  (or (get-in db [:relations r-str])
      (get-in g-db [:relations r-str])
      (when (contains? #{"isa" "vocab.rdf/type" "vocab.rdfs/subClassOf"} r-str)
        {:relation r-str :kind :property})))

(defn- compatible-object?
  "True when `rel-meta`'s `:kind` admits normalized object `b-node`."
  [rel-meta b-node]
  (let [k (or (:kind rel-meta) :property)
        bk (types/node-kind b-node)]
    (and (not= :unknown bk)
         (case k
           :object (not= :literal bk)
           (:datatype :annotation) (= :literal bk)
           true))))

(defn- canonical-rel-key
  "Maps `isa` to `vocab.rdf/type` so duplicate checks match."
  [r]
  (if (= "isa" r) "vocab.rdf/type" r))

(defn- premise-rab
  "The `[r a b]` an explanation premise triple `{:s :p :o}` of RDF terms says
   under `iris`, or nil when it does not name a kimun relation and nodes."
  [iris {:keys [s p o]}]
  (let [a (rdf-term->node iris s)
        b (rdf-term->node iris o)
        p-ref (when (contains? p :iri) (iri/iri->ref iris (:iri p)))
        r-str (when (= :term (:kind p-ref)) (:name p-ref))]
    (when (and (not= ::unmapped a) (not= ::unmapped b) (string? r-str))
      [(canonical-rel-key r-str) a b])))

(defn- premise-index
  "Map `[canonical-r a b]` -> the proposition `:id` a premise resolves to, over
   the propositions of `base-db` and the new `asserts` (`:calculated` ones of
   this run included). The same assertion may live in several contexts: the
   choice is stable (lowest id first) and never a proposition another one
   `:replaces`."
  [base-db asserts]
  (let [props (:propositions base-db)
        replaced (into #{} (keep :replaces) props)
        by-key (reduce (fn [m [id key]] (update m key (fnil conj []) id))
                       {}
                       (concat
                        (map (fn [p] [(:id p) [(canonical-rel-key (:r p)) (:a p) (:b p)]]) props)
                        (map (fn [{:keys [op pid]}] [pid [(canonical-rel-key (:r op)) (:a op) (:b op)]]) asserts)))]
    (into {}
          (map (fn [[k ids]]
                 (let [ordered (sort ids)]
                   [k (or (first (remove replaced ordered)) (first ordered))])))
          by-key)))

(defn- attach-explanation
  "Assert op `entry` (`{:op ... :pid ... :terms [s p o]}`) with the adapter
   explanation `e` attached: `:rule` and `:premises` (ids of the premises that
   are kimun propositions, in premise order) plus `:premises-unmapped` with the
   printed terms of the premises no proposition says (grammar triples or facts
   of relations declared without proposition)."
  [entry e rab->id iris]
  (let [{:keys [op]} entry
        pairs (map (fn [pt] [pt (premise-rab iris pt)]) (:premises e))
        ids (into [] (keep (fn [[_ k]] (some-> k rab->id))) pairs)
        unmapped (into [] (keep (fn [[pt k]]
                                   (when-not (and k (contains? rab->id k))
                                     (pr-str [(:s pt) (:p pt) (:o pt)]))))
                     pairs)]
    (cond-> (assoc op :rule (:rule e) :premises ids)
      (seq unmapped) (assoc :premises-unmapped unmapped))))

(defn reason-ops
  "Computes transaction ops `{:ops [...] :result {:engine :added :removed
   :unmapped :corrected-skipped}}` by exporting non-owlrl propositions of `db`
   to TriG (with grammar context IRIs overlaid), running `owlrl` via `eng`, and
   converting inferred triples back to `:calculated` assertions in
   `kimun.reasoned` excluding corrected proposition IDs. When the adapter
   explains a deduction (rule and premise triples), the assertion carries
   `:rule` and `:premises` (ids of the propositions the premises say, asserted
   or deduced in this same run) and `:premises-unmapped` for the premises no
   proposition says. `opts`: `:profile` (`:owlrl` or `:rdfs`) and `:grammar-db`
   (the grammar vocabularies, required)."
  ([host db eng opts]
   (let [profile (or (:profile opts) :owlrl)
         _ (when-not (#{:owlrl :rdfs} profile)
             (err/raise :reason/bad-profile
                        (str "reason profile must be :owlrl or :rdfs, got " (pr-str profile))
                        {:profile profile}))
         [base-db removed] (strip-owlrl db)
         g-db (or (:grammar-db opts)
                  (err/raise :rdf/no-grammar "the grammar vocabularies db (`:grammar-db`, kimun.vocabulary.grammar/grammar-db) is required" {}))
         export-db (update base-db :contexts #(merge (:contexts g-db) %))
         iris (iri/context-iris export-db)
         trig (:text (turtle/compile-db export-db {:format :trig :provenance? false}))
         ans (semantic/reason eng {:text trig :format :trig} profile)
         eng-ver (:engine ans)
         inferred-txt (:inferred ans)
         triples (if (str/blank? inferred-txt)
                   []
                   (:triples (semantic/triples eng inferred-txt :nquads)))
         existing (into #{}
                        (map (fn [p] [(canonical-rel-key (:r p)) (:a p) (:b p)]))
                        (:propositions base-db))
         corrected (corrected-prop-ids base-db)
         step (reduce
               (fn [acc {:keys [s p o]}]
                 (let [a (rdf-term->node iris s)
                       b (rdf-term->node iris o)
                       p-ref (when (contains? p :iri) (iri/iri->ref iris (:iri p)))
                       r-str (when (= :term (:kind p-ref)) (:name p-ref))
                       rel-meta (when r-str (relation-lookup base-db g-db r-str))]
                   (cond
                     (or (= ::unmapped a) (= ::unmapped b) (nil? r-str) (nil? rel-meta))
                     (update acc :unmapped inc)

                     (or (map? (:term a)) ;; unreachable guard; keeps :term plain
                         (not (map? a))   ;; subject must not be a literal
                         (and (= a b) (contains? #{"vocab.rdfs/subClassOf" "vocab.owl/sameAs"
                                                   "vocab.owl/equivalentClass" "vocab.rdfs/subPropertyOf"
                                                   "vocab.owl/equivalentProperty"} r-str))
                         (not (compatible-object? rel-meta b)))
                     (update acc :unmapped inc)

                     (contains? (:seen acc) [(canonical-rel-key r-str) a b])
                     acc

                     :else
                     (let [pid (db/proposition-id host {:r r-str :a a :b b :context reasoned-context})]
                       (if (contains? corrected pid)
                         (update acc :skipped inc)
                         (-> acc
                             (update :seen conj [(canonical-rel-key r-str) a b])
                             (update :asserts conj {:op {:op :assert
                                                          :r r-str
                                                          :a a
                                                          :b b
                                                          :context reasoned-context
                                                          :how :calculated
                                                          :by eng-ver
                                                          :at nil}
                                                    :pid pid
                                                    :terms [s p o]})))))))
               {:asserts [] :unmapped 0 :skipped 0 :seen existing}
               triples)
         expl-by-terms (into {} (map (fn [e] [[(:s e) (:p e) (:o e)] e])) (:explanations ans))
         rab->id (premise-index base-db (:asserts step))
         asserts (mapv (fn [{:keys [terms] :as entry}]
                         (if-let [e (get expl-by-terms terms)]
                           (attach-explanation entry e rab->id iris)
                           (:op entry)))
                       (:asserts step))
         used-grammar-rels (into #{}
                                 (keep (fn [{:keys [r]}]
                                         (when (and (not (get-in base-db [:relations r]))
                                                    (get-in g-db [:relations r]))
                                           r)))
                                 asserts)
         rel-ops (for [r (sort used-grammar-rels)
                       :let [meta (get-in g-db [:relations r])]]
                   {:op :def-relation
                    :relation (:name meta)
                    :doc (:doc meta)
                    :kind (:kind meta)
                    :context (:context meta)
                    :how (:how meta)
                    :by (:by meta)
                    :at (:at meta)})
         ops (cond-> []
               (pos? removed) (conj {:op :retract-by :how :calculated :by-prefix "owlrl "})
               (seq rel-ops) (into rel-ops)
               (seq asserts) (into asserts))]
     {:ops ops
      :result {:engine eng-ver
               :added (count asserts)
               :removed removed
               :unmapped (:unmapped step)
               :corrected-skipped (:skipped step)}})))
