(ns desk
  "Desk tasks and reviews ontology, SHACL shapes, and bidirectional document projections."
  {:iri "urn:kimun:desk:" :how :declared :by "kimun"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.skos :as skos]
            [vocab.sh :as sh]
            [vocab.dcterms :as dcterms]
            [vocab.prov :as prov]))

(relation isa "Binds files or targets matching A to class B." {:kind :object})

;; Task fields without standard dcterms / prov equivalents
(relation status "Lifecycle state of task A (SKOS concept B in desk/TaskStatus)." {:kind :object})
(relation tags "Labels or categorization tags attached to A." {:kind :datatype})
(relation current-node "Current execution ritual/DAG node of task A." {:kind :datatype})
(relation history "Operational lifecycle history entries recorded on task A." {:kind :datatype})
(relation references "Workspace or external reference strings cited by task A." {:kind :datatype})
(relation pills "Contextual pill identifiers linked by task A." {:kind :datatype})
(relation task-files "File path scopes declared in task A." {:kind :datatype})
(relation pointers "Typed semantic pointers declared on task A." {:kind :datatype})
(relation task-type "Specialized task subtype key (e.g. task.code, task.refactor) of task A." {:kind :datatype})
(relation inherits-from "Parent task(s) from which task A inherits criteria." {:kind :object})
(relation inherit-acceptance-context "Boolean indicating whether task A inherits parent acceptance context." {:kind :datatype})
(relation atoms "Knowledge atom identifiers linked to task A." {:kind :datatype})
(relation from-drawer "Drawer source path or id that originated task A." {:kind :datatype})
(relation closeout-evidence "Recorded closeout evidence identifiers on task A." {:kind :datatype})
(relation why "Rationale section body of task A." {:kind :datatype})
(relation goal "Goal section body of task A." {:kind :datatype})
(relation scope "Scope section body of task A." {:kind :datatype})
(relation implementation-path "Implementation Path section body of task A." {:kind :datatype})
(relation validation "Validation checklist item declared on task A." {:kind :datatype})
(relation done-when "Completion criterion section body of task A." {:kind :datatype})

;; Review fields without standard dcterms / prov equivalents
(relation kind "Review receipt kind of A (preflight, bundle, evidence, ...)." {:kind :datatype})
(relation fact "Verified evidence sub-kind of review A (tests, commit, document, ...)." {:kind :datatype})
(relation value "Observed value or locator verified by review A." {:kind :datatype})
(relation subject-ref "Plan DAG node reference reviewed by A when not targeting a document." {:kind :datatype})
(relation engine "Execution profile or human engine that produced review A." {:kind :datatype})
(relation run-dir "Evidence run directory path relative to repo root for review A." {:kind :datatype})
(relation input-sha256 "SHA-256 digest of the input payload reviewed by A." {:kind :datatype})
(relation contract-sha256 "SHA-256 digest of the subject contract reviewed by A." {:kind :datatype})
(relation output-sha256 "SHA-256 digest of the output produced during review A." {:kind :datatype})
(relation verdict "Disposition verdict of review A (pending, accepted, rejected, incomplete)." {:kind :datatype})
(relation reason "Short reason text recorded on review A." {:kind :datatype})
(relation disposed-at "ISO-8601 disposal timestamp of review A (empty while pending)." {:kind :datatype})
(relation disposed-by "Actor who disposed of review A." {:kind :datatype})
(relation disposition "Disposition narrative section of review A." {:kind :datatype})

;; Classes and task subtype hierarchy
(rdf/type desk/Task rdfs/Class)
(rdf/type desk/TaskCode rdfs/Class)
(rdf/type desk/TaskRefactor rdfs/Class)
(rdf/type desk/TaskDesign rdfs/Class)
(rdf/type desk/TaskAudit rdfs/Class)
(rdf/type desk/TaskMigration rdfs/Class)
(rdf/type desk/TaskDocs rdfs/Class)
(rdf/type desk/TaskResearch rdfs/Class)
(rdfs/subClassOf desk/TaskCode desk/Task)
(rdfs/subClassOf desk/TaskRefactor desk/Task)
(rdfs/subClassOf desk/TaskDesign desk/Task)
(rdfs/subClassOf desk/TaskAudit desk/Task)
(rdfs/subClassOf desk/TaskMigration desk/Task)
(rdfs/subClassOf desk/TaskDocs desk/Task)
(rdfs/subClassOf desk/TaskResearch desk/Task)
(rdf/type desk/Review rdfs/Class)

;; SKOS ConceptScheme and Concepts for Task status
(rdf/type desk/TaskStatus skos/ConceptScheme)

(rdf/type desk/status-draft skos/Concept)
(skos/inScheme desk/status-draft desk/TaskStatus)
(skos/prefLabel desk/status-draft "draft")

(rdf/type desk/status-active skos/Concept)
(skos/inScheme desk/status-active desk/TaskStatus)
(skos/prefLabel desk/status-active "active")

(rdf/type desk/status-ready-for-testing skos/Concept)
(skos/inScheme desk/status-ready-for-testing desk/TaskStatus)
(skos/prefLabel desk/status-ready-for-testing "ready_for_testing")

(rdf/type desk/status-closed skos/Concept)
(skos/inScheme desk/status-closed desk/TaskStatus)
(skos/prefLabel desk/status-closed "closed")

;; SHACL shapes
(sh/NodeShape desk/TaskShape
  {sh/targetClass desk/Task
   sh/property [{sh/path dcterms/identifier sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/status sh/maxCount 1
                 sh/in [desk/status-draft desk/status-active desk/status-ready-for-testing desk/status-closed]}
                {sh/path dcterms/abstract sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/tags sh/datatype xsd/string}
                {sh/path desk/current-node sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/history sh/datatype xsd/string}
                {sh/path desk/references sh/datatype xsd/string}
                {sh/path dcterms/requires sh/class desk/Task}
                {sh/path desk/pills sh/datatype xsd/string}
                {sh/path desk/task-files sh/datatype xsd/string}
                {sh/path desk/pointers sh/datatype xsd/string}
                {sh/path desk/task-type sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/inherits-from sh/class desk/Task}
                {sh/path desk/inherit-acceptance-context sh/maxCount 1 sh/datatype xsd/boolean}
                {sh/path desk/atoms sh/datatype xsd/string}
                {sh/path desk/from-drawer sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/closeout-evidence sh/datatype xsd/string}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path desk/why sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/goal sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/scope sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/implementation-path sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/validation sh/datatype xsd/string}
                {sh/path desk/done-when sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(sh/NodeShape desk/ReviewShape
  {sh/targetClass desk/Review
   sh/property [{sh/path dcterms/identifier sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/kind sh/minCount 1 sh/maxCount 1
                 sh/in ["preflight" "bundle" "reproduction" "goldens" "owner" "node" "evidence"]}
                {sh/path desk/fact sh/maxCount 1
                 sh/in ["" "tests" "commit" "atom" "materialization" "document" "external"]}
                {sh/path desk/value sh/maxCount 1 sh/datatype xsd/string}
                {sh/path dcterms/subject sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/subject-ref sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/engine sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path prov/wasAttributedTo sh/minCount 1 sh/maxCount 1 sh/nodeKind sh/IRI}
                {sh/path desk/run-dir sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/input-sha256 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/contract-sha256 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/output-sha256 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/verdict sh/minCount 1 sh/maxCount 1
                 sh/in ["pending" "accepted" "rejected" "incomplete"]}
                {sh/path desk/reason sh/maxCount 1 sh/datatype xsd/string}
                {sh/path dcterms/created sh/minCount 1 sh/maxCount 1 sh/datatype xsd/dateTime}
                {sh/path desk/disposed-at sh/maxCount 1 sh/datatype xsd/string
                 sh/pattern "^(|[0-9]{4}-[0-9]{2}-[0-9]{2}T.*)$"}
                {sh/path desk/disposed-by sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/tags sh/datatype xsd/string}
                {sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\S"}
                {sh/path dcterms/abstract sh/maxCount 1 sh/datatype xsd/string}
                {sh/path desk/disposition sh/maxCount 1 sh/datatype xsd/string}]})

(def task-template
  (str "---\n"
       "id: ⸢rev•id⸥\n"
       "status: ⸢optrev•status⸥\n"
       "summary: ⸢optrev•summary⸥\n"
       "tags: ⸢optrev,list•tags⸥\n"
       "current_node: ⸢optrev•current_node⸥\n"
       "history: ⸢optrev,list•history⸥\n"
       "references: ⸢optrev,list•references⸥\n"
       "depends_on: ⸢optrev,list•depends_on⸥\n"
       "pills: ⸢optrev,list•pills⸥\n"
       "files: ⸢optrev,list•files⸥\n"
       "pointers: ⸢optrev,list•pointers⸥\n"
       "task_type: ⸢optrev•task_type⸥\n"
       "inherits_from: ⸢optrev,list•inherits_from⸥\n"
       "inherit_acceptance_context: ⸢optrev•inherit_acceptance_context⸥\n"
       "atoms: ⸢optrev,list•atoms⸥\n"
       "from_drawer: ⸢optrev•from_drawer⸥\n"
       "closeout_evidence: ⸢optrev,list•closeout_evidence⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n\n"
       "## Rationale\n\n"
       "_Explain why this task exists or the business driver behind it._\n\n"
       "⸢rev•why⸥\n\n"
       "## Goal\n\n"
       "_Describe the concrete result this task must produce._\n\n"
       "⸢rev•goal⸥\n\n"
       "## Scope\n\n"
       "_State what is in scope and what is out of scope._\n\n"
       "⸢rev•scope⸥\n\n"
       "## Implementation Path\n\n"
       "_Outline the expected implementation route or affected surface._\n\n"
       "⸢rev•implementation_path⸥\n\n"
       "## Validation\n\n"
       "_List the checks required before this task can close._\n\n"
       "- ⸢rev,list•validation⸥\n\n"
       "## Done When\n\n"
       "_Name the observable condition that makes the task complete._\n\n"
       "⸢rev•done_when⸥\n"))

(def review-template
  (str "---\n"
       "# review-<task>-<kind>-<n>\n"
       "id: ⸢rev•id⸥\n"
       "# preflight | bundle | reproduction | goldens | owner | node | evidence\n"
       "kind: ⸢rev•kind⸥\n"
       "# kind evidence only: tests | commit | atom | materialization | document | external\n"
       "fact: ⸢rev•fact⸥\n"
       "# kind evidence only: what the producer verified, one item per line\n"
       "value: ⸢rev•value⸥\n"
       "# doc:<Model>:<id> or empty for reviews of plan nodes\n"
       "subject: ⸢rev•subject⸥\n"
       "# <plan>/dag.yaml#node:<ID>; empty when subject names a document\n"
       "subject_ref: ⸢rev•subject_ref⸥\n"
       "# RuntimeProfileDoc name or \"human\"\n"
       "engine: ⸢rev•engine⸥\n"
       "actor: ⸢rev•actor⸥\n"
       "# Run evidence directory under runs/, relative to the project root\n"
       "run_dir: ⸢rev•run_dir⸥\n"
       "input_sha256: ⸢rev•input_sha256⸥\n"
       "# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest\n"
       "contract_sha256: ⸢rev•contract_sha256⸥\n"
       "output_sha256: ⸢rev•output_sha256⸥\n"
       "# pending | accepted | rejected | incomplete\n"
       "verdict: ⸢rev•verdict⸥\n"
       "reason: ⸢rev•reason⸥\n"
       "# ISO 8601 timestamp\n"
       "created_at: ⸢rev•created_at⸥\n"
       "# ISO 8601 timestamp, empty while pending\n"
       "disposed_at: ⸢rev•disposed_at⸥\n"
       "disposed_by: ⸢rev•disposed_by⸥\n"
       "# e.g. system:deskops\n"
       "tags: ⸢rev•tags⸥\n"
       "---\n\n"
       "# ⸢rev•title⸥\n\n"
       "## Summary\n\n"
       "_Summarize what was reviewed and the evidence this receipt records._\n\n"
       "⸢rev•summary⸥\n\n"
       "## Disposition\n\n"
       "_Record the verdict rationale and who disposed of the review._\n\n"
       "⸢rev•disposition⸥\n"))

(def-projection TaskDoc
  "Projection between `desk/tasks/task-*.md` and `desk/Task` + `desk/TaskShape`.
   Las líneas de consigna de la plantilla (`_Explain why…_`, `_Name the observable condition…_`)
   son texto para el lector, no un valor: una sección las lleva o no, y su cuerpo se extrae
   igual (el ancla de un paso lee el bloque que nombra, `kimun.lib.models.selector`). Lo que sí
   hace falta es la sección: sin ella el campo queda vacío y el doctor lo denuncia como
   `shapes/Violation` de `desk/done-when`."
  {:class desk/Task
   :shape desk/TaskShape
   :template task-template
   :fields {dcterms/identifier {:key "id" :placement :frontmatter}
            desk/status {:key "status" :placement :frontmatter}
            dcterms/abstract {:key "summary" :placement :frontmatter}
            desk/tags {:key "tags" :placement :frontmatter}
            desk/current-node {:key "current_node" :placement :frontmatter}
            desk/history {:key "history" :placement :frontmatter}
            desk/references {:key "references" :placement :frontmatter}
            dcterms/requires {:key "depends_on" :placement :frontmatter}
            desk/pills {:key "pills" :placement :frontmatter}
            desk/task-files {:key "files" :placement :frontmatter}
            desk/pointers {:key "pointers" :placement :frontmatter}
            desk/task-type {:key "task_type" :placement :frontmatter}
            desk/inherits-from {:key "inherits_from" :placement :frontmatter}
            desk/inherit-acceptance-context {:key "inherit_acceptance_context" :placement :frontmatter}
            desk/atoms {:key "atoms" :placement :frontmatter}
            desk/from-drawer {:key "from_drawer" :placement :frontmatter}
            desk/closeout-evidence {:key "closeout_evidence" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}
            desk/why {:key "why" :placement :section :title "Rationale"}
            desk/goal {:key "goal" :placement :section :title "Goal"}
            desk/scope {:key "scope" :placement :section :title "Scope"}
            desk/implementation-path {:key "implementation_path" :placement :section :title "Implementation Path"}
            desk/validation {:key "validation" :placement :section :title "Validation"}
            desk/done-when {:key "done_when" :placement :section :title "Done When"}}})

(def-projection ReviewDoc
  "Projection between `desk/reviews/**/*.md` and `desk/Review` + `desk/ReviewShape`."
  {:class desk/Review
   :shape desk/ReviewShape
   :template review-template
   :fields {dcterms/identifier {:key "id" :placement :frontmatter}
            desk/kind {:key "kind" :placement :frontmatter}
            desk/fact {:key "fact" :placement :frontmatter}
            desk/value {:key "value" :placement :frontmatter}
            dcterms/subject {:key "subject" :placement :frontmatter}
            desk/subject-ref {:key "subject_ref" :placement :frontmatter}
            desk/engine {:key "engine" :placement :frontmatter}
            prov/wasAttributedTo {:key "actor" :placement :frontmatter}
            desk/run-dir {:key "run_dir" :placement :frontmatter}
            desk/input-sha256 {:key "input_sha256" :placement :frontmatter}
            desk/contract-sha256 {:key "contract_sha256" :placement :frontmatter}
            desk/output-sha256 {:key "output_sha256" :placement :frontmatter}
            desk/verdict {:key "verdict" :placement :frontmatter}
            desk/reason {:key "reason" :placement :frontmatter}
            dcterms/created {:key "created_at" :placement :frontmatter}
            desk/disposed-at {:key "disposed_at" :placement :frontmatter}
            desk/disposed-by {:key "disposed_by" :placement :frontmatter}
            desk/tags {:key "tags" :placement :frontmatter}
            dcterms/title {:key "title" :placement :title}
            dcterms/abstract {:key "summary" :placement :section :title "Summary"}
            desk/disposition {:key "disposition" :placement :section :title "Disposition"}}})

(isa (files "desk/tasks/task-*.md") desk/Task)
(isa (files "desk/reviews/**/*.md") desk/Review)
