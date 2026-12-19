(ns kimun.rdf.specir-project
  "Deterministic projection of `specir.core` (`D9`) into RDF/RDFS/SHACL/PROV-O
   Turtle with explicit `:lost` coverage tracking. Every primitive kind and
   relation in `kimun.specir-core.interface/primitives` must have a rule here;
   unmapped terms are emitted into `:lost`."
  (:require [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.rdf.engine :as engine]
            [kimun.rdf.process :as process]
            [kimun.specir-core.interface :as specir]))

(def specir-ns
  "Base namespace IRI for `specir.core` RDF terms."
  "urn:kimun:specir:")

(def kind-iris
  "Deterministic RDF class IRIs covering every `specir.core` primitive kind."
  {"Class"      "rdfs:Class"
   "Interface"  "specir:Interface"
   "Brick"      "specir:Brick"
   "Piece"      "specir:Piece"
   "Port"       "specir:Port"
   "DataType"   "specir:DataType"
   "Field"      "specir:Field"
   "Effect"     "odrl:Action"
   "Constraint" "sh:Constraint"
   "Anchor"     "prov:Entity"})

(def relation-iris
  "Deterministic RDF predicate IRIs covering every `specir.core` relation."
  {"specir.core/isa"            "rdf:type"
   "specir.core/extends"        "rdfs:subClassOf"
   "specir.core/implements"     "specir:implements"
   "specir.core/has-port"       "specir:hasPort"
   "specir.core/port-direction" "specir:portDirection"
   "specir.core/port-type"      "specir:portType"
   "specir.core/connects"       "specir:connects"
   "specir.core/has-field"      "specir:hasField"
   "specir.core/field-type"     "specir:fieldType"
   "specir.core/has-effect"     "specir:hasEffect"
   "specir.core/has-constraint" "specir:hasConstraint"
   "specir.core/anchored-at"    "prov:hadPrimarySource"
   "specir.core/doc"            "rdfs:comment"})

(def prefix-header
  "Standard Turtle prefixes emitted for `specir.core` projections and shapes."
  (str "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .\n"
       "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
       "@prefix sh: <http://www.w3.org/ns/shacl#> .\n"
       "@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .\n"
       "@prefix prov: <http://www.w3.org/ns/prov#> .\n"
       "@prefix odrl: <http://www.w3.org/ns/odrl/2/> .\n"
       "@prefix specir: <" specir-ns "> .\n"))

(def specir-shapes-turtle
  "SHACL shapes graph validating structural invariants of projected `specir.core` RDF."
  (str prefix-header "\n"
       "specir:PortShape a sh:NodeShape ;\n"
       "  sh:targetClass specir:Port ;\n"
       "  sh:property [\n"
       "    sh:path specir:portDirection ;\n"
       "    sh:minCount 1 ;\n"
       "    sh:maxCount 1 ;\n"
       "    sh:in ( \"in\" \"out\" ) ;\n"
       "    sh:message \"specir:Port must have exactly one portDirection in ('in', 'out').\"\n"
       "  ] ;\n"
       "  sh:property [\n"
       "    sh:path specir:portType ;\n"
       "    sh:minCount 1 ;\n"
       "    sh:message \"specir:Port must declare a portType.\"\n"
       "  ] .\n\n"
       "specir:BrickShape a sh:NodeShape ;\n"
       "  sh:targetClass specir:Brick ;\n"
       "  sh:property [\n"
       "    sh:path rdfs:comment ;\n"
       "    sh:minCount 1 ;\n"
       "    sh:message \"specir:Brick must declare a doc (rdfs:comment).\"\n"
       "  ] .\n\n"
       "specir:FieldShape a sh:NodeShape ;\n"
       "  sh:targetClass specir:Field ;\n"
       "  sh:property [\n"
       "    sh:path specir:fieldType ;\n"
       "    sh:minCount 1 ;\n"
       "    sh:message \"specir:Field must declare a fieldType.\"\n"
       "  ] .\n"))

(defn- escape-ttl-str
  "Escapes string `s` for a double-quoted Turtle literal."
  [s]
  (-> (str s)
      (str/replace "\\" "\\\\")
      (str/replace "\"" "\\\"")
      (str/replace "\n" "\\n")
      (str/replace "\r" "\\r")
      (str/replace "\t" "\\t")))

(defn- term->iri
  "Deterministically turns a `specir.core` entity term string into a full `<urn:kimun:specir:...>` IRI."
  [term-str]
  (let [safe (str/replace (str term-str) #"[^A-Za-z0-9._:/-]" "_")]
    (str "<" specir-ns "entity/" safe ">")))

(defn- render-object
  "Renders proposition object `b` as a Turtle object string, returning `{:turtle :lost}`."
  [r b]
  (cond
    (and (= "specir.core/isa" r) (map? b) (contains? b :term))
    (if-let [iri (get kind-iris (:term b))]
      {:turtle iri :lost nil}
      {:turtle (term->iri (:term b))
       :lost {:what :kind :id (:term b) :reason "unmapped specir.core kind"}})

    (and (map? b) (contains? b :term))
    {:turtle (term->iri (:term b)) :lost nil}

    (string? b)
    {:turtle (str "\"" (escape-ttl-str b) "\"") :lost nil}

    (boolean? b)
    {:turtle (str "\"" b "\"^^xsd:boolean") :lost nil}

    (integer? b)
    {:turtle (str "\"" b "\"^^xsd:integer") :lost nil}

    (keyword? b)
    {:turtle (str "\"" (escape-ttl-str (name b)) "\"") :lost nil}

    :else
    {:turtle nil
     :lost {:what :object :id (pr-str b) :reason (str "unsupported object shape for " r)}}))

(defn uncovered-primitives
  "Checks `specir.core/primitives` against `kind-iris` and `relation-iris`.
   Returns a vector of missing primitive descriptors (empty when 100% covered)."
  []
  (let [missing-kinds (for [k (sort (:kinds specir/primitives))
                            :when (not (contains? kind-iris k))]
                        {:what :kind :id k :reason "missing kind projection rule"})
        missing-rels (for [r (sort (:relations specir/primitives))
                           :when (not (contains? relation-iris r))]
                       {:what :relation :id r :reason "missing relation projection rule"})]
    (vec (concat missing-kinds missing-rels))))

(defn project-specir
  "Projects all `specir.core` propositions in `db` into deterministic Turtle +
   SHACL shapes, returning a uniform Ring 3 envelope:
   `{:data {:turtle :shapes-turtle :triples} :projection :specir.core->rdf :lost [...] :looked {...} :empty-reason ...}`."
  [db]
  (let [props (->> (:propositions db)
                   (filter #(= specir/context-name (:context %)))
                   (sort-by (juxt :r #(pr-str (:a %)) #(pr-str (:b %)))))
        schema-lost (uncovered-primitives)]
    (if (empty? props)
      {:data {:turtle (str prefix-header "\n")
              :shapes-turtle specir-shapes-turtle
              :triples 0}
       :projection :specir.core->rdf
       :lost schema-lost
       :looked {:context specir/context-name :propositions 0}
       :empty-reason "no specir.core propositions in db"}
      (let [lines-and-lost
            (for [p props
                  :let [r (:r p)
                        pred (get relation-iris r)]]
              (if-not pred
                {:line nil
                 :lost {:what :relation :id r :prop-id (:id p) :reason "unmapped specir.core relation"}}
                (let [subj (if (and (map? (:a p)) (contains? (:a p) :term))
                             (term->iri (:term (:a p)))
                             (term->iri (pr-str (:a p))))
                      {:keys [turtle lost]} (render-object r (:b p))]
                  (if turtle
                    {:line (str subj " " pred " " turtle " .")
                     :lost lost}
                    {:line nil :lost lost}))))
            triples (vec (keep :line lines-and-lost))
            lost (vec (concat schema-lost (keep :lost lines-and-lost)))]
        {:data {:turtle (str prefix-header "\n" (str/join "\n" triples) "\n")
                :shapes-turtle specir-shapes-turtle
                :triples (count triples)}
         :projection :specir.core->rdf
         :lost lost
         :looked {:context specir/context-name
                  :propositions (count props)
                  :kinds-mapped (count kind-iris)
                  :relations-mapped (count relation-iris)}
         :empty-reason nil}))))

(defn validate-specir-rdf
  "Projects `db` via `project-specir` and validates the resulting Turtle against
   `specir-shapes-turtle` using `pyshacl` via the semantic adapter (or injected
   `eng`). Returns `{:conforms bool :results [...] :lost [...] :engine ...}`."
  ([db] (validate-specir-rdf db nil))
  ([db eng]
   (let [proj (project-specir db)
         {:keys [turtle shapes-turtle triples]} (:data proj)
         e (or eng (process/engine))
         res (engine/validate e
                              {:text turtle :format :turtle}
                              {:text shapes-turtle :format :turtle})]
     {:conforms (boolean (:conforms res))
      :results (vec (:results res))
      :engine (:engine res)
      :triples triples
      :lost (:lost proj)})))
