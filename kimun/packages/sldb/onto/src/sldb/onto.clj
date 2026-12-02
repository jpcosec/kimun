(ns sldb.onto
  "SLDB Ring 1 ontology package over standard vocabularies (`dcterms`, `prov`,
   `skos`, `rdfs`, `sh`): defines `WorkItem`, `SpecTask`, `ReviewNote`,
   semantic-export classes (`Document`, `Section`, `Model`, `SemanticTag`),
   SKOS concept schemes (`WorkItemStatus`, `ReviewVerdict`), and SHACL shapes."
  {:iri "urn:kimun:pkg:sldb:onto:" :vocab vocab.dcterms :how :declared :by "sldb"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.skos :as skos]
            [vocab.sh :as sh]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]))

(relation isa "Binds files matching A to SLDB domain class B." {:kind :object})

;; Domain & semantic-export relations outside dcterms/prov
(relation status "Lifecycle state concept B of work item A." {:kind :object})
(relation tags "Semantic tags attached to entity A." {:kind :datatype})
(relation goal "Observable goal section text of task A." {:kind :datatype})
(relation verdict "Review verdict concept B of review note A." {:kind :object})
(relation model-name "SLDB model name recorded on migrated entity A." {:kind :datatype})
(relation section-path "Heading breadcrumb path recorded on migrated section A." {:kind :datatype})
(relation semantic-parent "Hierarchical parent semantic tag B of tag A." {:kind :object})
(relation semantic-equivalent "Equivalent semantic tag B of tag A." {:kind :object})
(relation has-section "Links document A to extracted section B." {:kind :object})
(relation has-model "Links store/package A to declared model B." {:kind :object})
(relation has-document "Links model A to document instance B." {:kind :object})

;; Classes
(rdf/type sldb.onto/WorkItem rdfs/Class)
(rdf/type sldb.onto/SpecTask rdfs/Class)
(rdfs/subClassOf sldb.onto/SpecTask sldb.onto/WorkItem)
(rdf/type sldb.onto/ReviewNote rdfs/Class)
(rdf/type sldb.onto/Document rdfs/Class)
(rdf/type sldb.onto/Section rdfs/Class)
(rdf/type sldb.onto/Model rdfs/Class)
(rdf/type sldb.onto/SemanticTag rdfs/Class)

;; SKOS WorkItemStatus scheme & concepts
(rdf/type sldb.onto/WorkItemStatus skos/ConceptScheme)

(rdf/type sldb.onto/status-open skos/Concept)
(skos/inScheme sldb.onto/status-open sldb.onto/WorkItemStatus)
(skos/prefLabel sldb.onto/status-open "open")

(rdf/type sldb.onto/status-active skos/Concept)
(skos/inScheme sldb.onto/status-active sldb.onto/WorkItemStatus)
(skos/prefLabel sldb.onto/status-active "active")

(rdf/type sldb.onto/status-closed skos/Concept)
(skos/inScheme sldb.onto/status-closed sldb.onto/WorkItemStatus)
(skos/prefLabel sldb.onto/status-closed "closed")

;; SKOS ReviewVerdict scheme & concepts
(rdf/type sldb.onto/ReviewVerdict skos/ConceptScheme)

(rdf/type sldb.onto/verdict-accepted skos/Concept)
(skos/inScheme sldb.onto/verdict-accepted sldb.onto/ReviewVerdict)
(skos/prefLabel sldb.onto/verdict-accepted "accepted")

(rdf/type sldb.onto/verdict-rejected skos/Concept)
(skos/inScheme sldb.onto/verdict-rejected sldb.onto/ReviewVerdict)
(skos/prefLabel sldb.onto/verdict-rejected "rejected")

;; SHACL Shapes aligned with SLDB_1 synthetic & document models
(sh/NodeShape sldb.onto/WorkItemShape
  {sh/targetClass sldb.onto/WorkItem
   sh/property [{sh/path dcterms/identifier sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path sldb.onto/status sh/minCount 1 sh/maxCount 1
                 sh/in [sldb.onto/status-open sldb.onto/status-active sldb.onto/status-closed]}
                {sh/path sldb.onto/tags sh/datatype xsd/string}
                {sh/path dcterms/requires sh/class sldb.onto/WorkItem}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path dcterms/abstract sh/maxCount 1 sh/datatype xsd/string}]})

(sh/NodeShape sldb.onto/SpecTaskShape
  {sh/targetClass sldb.onto/SpecTask
   sh/property [{sh/path dcterms/identifier sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path sldb.onto/status sh/minCount 1 sh/maxCount 1
                 sh/in [sldb.onto/status-open sldb.onto/status-active sldb.onto/status-closed]}
                {sh/path prov/wasAttributedTo sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path sldb.onto/tags sh/datatype xsd/string}
                {sh/path dcterms/requires sh/class sldb.onto/WorkItem}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path sldb.onto/goal sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path dcterms/abstract sh/maxCount 1 sh/datatype xsd/string}]})

(sh/NodeShape sldb.onto/ReviewNoteShape
  {sh/targetClass sldb.onto/ReviewNote
   sh/property [{sh/path dcterms/identifier sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path dcterms/subject sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path sldb.onto/verdict sh/minCount 1 sh/maxCount 1
                 sh/in [sldb.onto/verdict-accepted sldb.onto/verdict-rejected]}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}]})
