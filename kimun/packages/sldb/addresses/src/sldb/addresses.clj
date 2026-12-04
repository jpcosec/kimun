(ns sldb.addresses
  "sldb's address dialect, declared by sldb as a Ring 1 model (the two spaces of
   `SLDB_1/sldb/docs/architecture/one-address-grammar-two-spaces.md` §2). kimun
   knows no address grammar: an address is a plain term whose name is the
   address (`st/TaskDoc/@status`, `desk:st/TaskDoc`, `se/UI.view`), with the
   term IRI of its store; this package says what each address is (a class),
   how addresses hang from each other (relations) and which strings are
   well formed (`sh:pattern` over `address`, the address string), so SHACL
   reports an inconsistent address. `se/<tag>` names a concept; what is under
   it is kimun's generic `members-under` over that concept.

   | address                           | class               | hangs from (relation) |
   |-----------------------------------|---------------------|-----------------------|
   | `[store:]st/<Model>`              | `ModelAddress`      |                       |
   | `[store:]st/<Model>/@<field>`     | `FieldAddress`      | `field-of` model      |
   | `[store:]st/<Model>/<doc>`        | `DocumentAddress`   | `document-of` model   |
   | `[store:]st/<Model>/<doc>/<f>/…`  | `FieldPathAddress`  | `path-of` document    |
   | `[store:]st/<Model>/<doc>#<sec>`  | `SectionAddress`    | `section-of` document |
   | `[store:]se/<tag.dotted>`         | `SemanticAddress`   | `names-concept` tag   |"
  {:iri "urn:kimun:pkg:sldb:addresses:" :how :declared :by "sldb"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.sh :as sh]))

(relation address "The address string of node A in sldb's grammar." {:kind :datatype})
(relation field-of "Field address A is a field of the schema of model address B." {:kind :object})
(relation document-of "Document address A is a document of model address B." {:kind :object})
(relation path-of "Field-path address A is a field (path) inside document address B." {:kind :object})
(relation section-of "Section address A is a section of document address B." {:kind :object})
(relation names-concept "Semantic address A names concept (tag) B." {:kind :object})

;; Classes
(rdf/type sldb.addresses/Address rdfs/Class)
(rdf/type sldb.addresses/StructuralAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/StructuralAddress sldb.addresses/Address)
(rdf/type sldb.addresses/ModelAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/ModelAddress sldb.addresses/StructuralAddress)
(rdf/type sldb.addresses/FieldAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/FieldAddress sldb.addresses/StructuralAddress)
(rdf/type sldb.addresses/DocumentAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/DocumentAddress sldb.addresses/StructuralAddress)
(rdf/type sldb.addresses/FieldPathAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/FieldPathAddress sldb.addresses/StructuralAddress)
(rdf/type sldb.addresses/SectionAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/SectionAddress sldb.addresses/StructuralAddress)
(rdf/type sldb.addresses/SemanticAddress rdfs/Class)
(rdfs/subClassOf sldb.addresses/SemanticAddress sldb.addresses/Address)

;; Shapes: the grammar as patterns, the hierarchy as cardinality and class
(sh/NodeShape sldb.addresses/ModelAddressShape
  {sh/targetClass sldb.addresses/ModelAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?st/[^/#@][^/#]*$"}]})

(sh/NodeShape sldb.addresses/FieldAddressShape
  {sh/targetClass sldb.addresses/FieldAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?st/[^/#@][^/#]*/@[^/#]+$"}
                {sh/path sldb.addresses/field-of sh/minCount 1 sh/maxCount 1
                 sh/class sldb.addresses/ModelAddress}]})

(sh/NodeShape sldb.addresses/DocumentAddressShape
  {sh/targetClass sldb.addresses/DocumentAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?st/[^/#@][^/#]*/[^/#@][^/#]*$"}
                {sh/path sldb.addresses/document-of sh/minCount 1 sh/maxCount 1
                 sh/class sldb.addresses/ModelAddress}]})

(sh/NodeShape sldb.addresses/FieldPathAddressShape
  {sh/targetClass sldb.addresses/FieldPathAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?st/[^/#@][^/#]*/[^/#@][^/#]*(/[^/#]+)+$"}
                {sh/path sldb.addresses/path-of sh/minCount 1 sh/maxCount 1
                 sh/class sldb.addresses/DocumentAddress}]})

(sh/NodeShape sldb.addresses/SectionAddressShape
  {sh/targetClass sldb.addresses/SectionAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?st/[^/#@][^/#]*/[^/#@][^/#]*#\\S.*$"}
                {sh/path sldb.addresses/section-of sh/minCount 1 sh/maxCount 1
                 sh/class sldb.addresses/DocumentAddress}]})

(sh/NodeShape sldb.addresses/SemanticAddressShape
  {sh/targetClass sldb.addresses/SemanticAddress
   sh/property [{sh/path sldb.addresses/address sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^([a-z][a-z0-9-]*:)?se/[^/#.]+(\\.[^/#.]+)*$"}
                {sh/path sldb.addresses/names-concept sh/minCount 1 sh/maxCount 1}]})
