FILE:desk/tasks/task-prov-o-completo-para-how-by-decision-24-sobre-estandares.md
---
sldb:
  by: agent
  at: '2026-12-16T00:00:36Z'
  authority: generated
  via: create_document
id: task-prov-o-completo-para-how-by-decision-24-sobre-estandares
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# PROV-O completo para :how/:by (decisión 24 sobre estándares)

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-15 («dale entonces»): la decisión 24 se reescribe sobre PROV-O ya enviado (resources/kimun/vocab/prov.clj). Hoy components/rdf/src/kimun/rdf/turtle.cljc exporta kimun:how para todo :how, prov:wasAttributedTo para :by y prov:wasGeneratedBy solo para :observed; :declared, :calculated y :proposed no tienen su forma PROV y la retracción no existe como prov:wasInvalidatedBy.

## Goal

_Describe the concrete result this task must produce._

Cada :how de una proposición se expresa en PROV-O al exportar a RDF: :declared → prov:wasAttributedTo del autor con la actividad de declaración (archivo:línea); :observed → prov:wasGeneratedBy la lectura (ya existe); :calculated → prov:wasGeneratedBy la actividad de cálculo (p.ej. owlrl); :proposed → prov:wasGeneratedBy la actividad del hook :propose. kimun:how se mantiene como índice.

## Scope

_State what is in scope and what is out of scope._

components/rdf/src/kimun/rdf/turtle.cljc (tabla de mapeo :to por :how) y sus tests; docs/v2/drafts/preguntas-abiertas.md fila 24/31/35 si cambia algo del mapeo. Sin tocar el :how interno de graph/db.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf

## Done When

_Name the observable condition that makes the task complete._

Un test exporta a RDF un proyecto con una proposición de cada :how (declared, observed, calculated, proposed) y cada una trae su tripleta prov:wasGeneratedBy o prov:wasAttributedTo hacia una prov:Activity/prov:Agent tipada; bb lint y los tests de components/rdf verdes.

FILE:instruccion
Cold-bundle de la tarea task-prov-o-completo-para-how-by-decision-24-sobre-estandares: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.rdf

