(ns kimun.lib.rdf.reason
  "OWL RL / RDFS deductive reasoning via the semantic adapter (`owlrl`) and
   grammar-layer overlay (`vocab.rdf`, `vocab.rdfs`, `vocab.owl`, `vocab.prov`,
   `vocab.sh`). Recomputes `:calculated` facts from scratch on each `(reason)`
   call and skips any proposition explicitly marked by `(correct! ...)`."
  (:require [clojure.string :as str]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.graph.types :as types]
            [kimun.lib.rdf.engine :as engine]
            [kimun.lib.rdf.iri :as iri]
            [kimun.lib.rdf.process :as process]
            [kimun.lib.rdf.turtle :as turtle]
            [kimun.lib.session.session :as session]))

(def reasoned-context
  "The context assigned to inferred propositions produced by `owlrl`."
  "kimun.reasoned")

(def grammar-prefixes
  "Compiled vocabularies forming the always-available grammar layer."
  ["rdf" "rdfs" "owl" "prov" "sh"])

(def ^:private xsd-ns
  "XSD datatype IRI prefix."
  "http://www.w3.org/2001/XMLSchema#")

(def ^:private grammar-cache
  "Lazy cached in-memory grammar vocabulary db (avoids Datalevin 511B limit)."
  (atom nil))

(defn grammar-db
  "Returns a cached in-memory `kimun.kernel.graph.db` holding `vocab.rdf`,
   `vocab.rdfs`, `vocab.owl`, `vocab.prov`, and `vocab.sh` without touching disk
   or Datalevin."
  []
  (or @grammar-cache
      (let [s (session/open)]
        (doseq [p grammar-prefixes]
          (session/ensure-vocab! s p))
        (let [d (:db (session/snapshot s))]
          (reset! grammar-cache d)
          d))))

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
        (:struct :semantic) {:term (iri/address-term r)}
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

(defn reason-ops
  "Computes transaction ops `{:ops [...] :result {:engine :added :removed
   :unmapped :corrected-skipped}}` by exporting non-owlrl propositions of `db`
   to TriG (with grammar context IRIs overlaid), running `owlrl` via `eng`, and
   converting inferred triples back to `:calculated` assertions in
   `kimun.reasoned` excluding corrected proposition IDs."
  ([host db] (reason-ops host db (process/engine) {}))
  ([host db eng opts]
   (let [profile (or (:profile opts) :owlrl)
         _ (when-not (#{:owlrl :rdfs} profile)
             (err/raise :reason/bad-profile
                        (str "reason profile must be :owlrl or :rdfs, got " (pr-str profile))
                        {:profile profile}))
         [base-db removed] (strip-owlrl db)
         g-db (grammar-db)
         export-db (update base-db :contexts #(merge (:contexts g-db) %))
         iris (iri/context-iris export-db)
         trig (:text (turtle/compile-db export-db {:format :trig :provenance? false}))
         ans (engine/reason eng {:text trig :format :trig} profile)
         eng-ver (:engine ans)
         inferred-txt (:inferred ans)
         triples (if (str/blank? inferred-txt)
                   []
                   (:triples (engine/triples eng inferred-txt :nquads)))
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
                             (update :asserts conj {:op :assert
                                                    :r r-str
                                                    :a a
                                                    :b b
                                                    :context reasoned-context
                                                    :how :calculated
                                                    :by eng-ver
                                                    :at nil})))))))
               {:asserts [] :unmapped 0 :skipped 0 :seen existing}
               triples)
         used-grammar-rels (into #{}
                                 (keep (fn [{:keys [r]}]
                                         (when (and (not (get-in base-db [:relations r]))
                                                    (get-in g-db [:relations r]))
                                           r)))
                                 (:asserts step))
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
               (seq (:asserts step)) (into (:asserts step)))]
     {:ops ops
      :result {:engine eng-ver
               :added (count (:asserts step))
               :removed removed
               :unmapped (:unmapped step)
               :corrected-skipped (:skipped step)}})))
