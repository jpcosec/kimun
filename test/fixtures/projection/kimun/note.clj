(ns note.model
  "Sample projection ontology, SHACL shape, and document projection fixture."
  {:iri "urn:kimun:test:note:" :how :declared :by "test"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.skos :as skos]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]
            [vocab.sh :as sh]))

(relation isa "Binds file or target A to class B." {:kind :object})
(relation id "Stable note identifier." {:kind :datatype})
(relation status "Lifecycle state of note A (SKOS concept B)." {:kind :object})
(relation priority "Integer priority of note A." {:kind :datatype})
(relation published "Boolean flag." {:kind :datatype})
(relation tags "Tags on note A." {:kind :datatype})
(relation body "Markdown body of note A." {:kind :datatype})

(rdf/type note.model/Note rdfs/Class)
(rdf/type note.model/NoteStatus skos/ConceptScheme)

(rdf/type note.model/status-draft skos/Concept)
(skos/inScheme note.model/status-draft note.model/NoteStatus)
(skos/prefLabel note.model/status-draft "draft")

(rdf/type note.model/status-active skos/Concept)
(skos/inScheme note.model/status-active note.model/NoteStatus)
(skos/prefLabel note.model/status-active "active")

(sh/NodeShape note.model/NoteShape
  {sh/targetClass note.model/Note
   sh/property [{sh/path note.model/id sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path note.model/status sh/minCount 1 sh/maxCount 1 sh/in [note.model/status-draft note.model/status-active]}
                {sh/path note.model/priority sh/maxCount 1 sh/datatype xsd/integer}
                {sh/path note.model/published sh/maxCount 1 sh/datatype xsd/boolean}
                {sh/path dcterms/created sh/maxCount 1 sh/datatype xsd/date}
                {sh/path prov/wasAttributedTo sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path dcterms/requires sh/class note.model/Note}
                {sh/path note.model/tags sh/datatype xsd/string}
                {sh/path note.model/body sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def note-template
  (str "---\n"
       "id: ⸢rev•id⸥\n"
       "status: ⸢rev•status⸥\n"
       "priority: ⸢optrev•priority⸥\n"
       "published: ⸢optrev•published⸥\n"
       "created: ⸢optrev•created⸥\n"
       "author: ⸢optrev•author⸥\n"
       "depends_on: ⸢optrev,list•depends_on⸥\n"
       "tags: ⸢optrev,list•tags⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n\n"
       "## Body\n\n"
       "⸢rev•body⸥\n"))

(def-projection NoteDoc
  "Sample Markdown note projected from Note + NoteShape."
  {:class note.model/Note
   :shape note.model/NoteShape
   :template note-template
   :fields {note.model/id {:key "id" :placement :frontmatter}
            note.model/status {:key "status" :placement :frontmatter}
            note.model/priority {:key "priority" :placement :frontmatter}
            note.model/published {:key "published" :placement :frontmatter}
            dcterms/created {:key "created" :placement :frontmatter}
            prov/wasAttributedTo {:key "author" :placement :frontmatter}
            dcterms/requires {:key "depends_on" :placement :frontmatter}
            note.model/tags {:key "tags" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}
            note.model/body {:key "body" :placement :section :title "Body"}}})

(isa (files "notes/note-*.md") note.model/Note)
