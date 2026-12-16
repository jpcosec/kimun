FILE:desk/tasks/task-politicas-de-aceptacion-como-odrl-decision-35-sobre-estandares.md
---
sldb:
  by: agent
  at: '2026-12-16T00:00:40Z'
  authority: generated
  via: create_document
id: task-politicas-de-aceptacion-como-odrl-decision-35-sobre-estandares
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

# Políticas de aceptación como ODRL (decisión 35 sobre estándares)

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-15: la decisión 35 (autoridad humana) se reescribe como odrl:Policy/odrl:Permission del vocabulario ya enviado (resources/kimun/vocab/odrl.clj). Hoy la política de un aporte es :edit-policy {:decision :accept|:propose|:discard} en def-projection (components/graph/src/kimun/graph/db.cljc normalize-edit-policy), sin ODRL.

## Goal

_Describe the concrete result this task must produce._

La política de aceptación de aportes se declara y exporta como ODRL: :edit-policy acepta además una referencia a una odrl:Policy declarada (odrl:Permission con odrl:assignee y odrl:action), y al exportar a RDF cada :edit-policy existente sale como odrl:Policy equivalente.

## Scope

_State what is in scope and what is out of scope._

components/graph/src/kimun/graph/db.cljc (normalize-edit-policy), el punto donde se aplica la decisión de edit-policy, components/rdf/src/kimun/rdf/turtle.cljc (mapeo a odrl), tests. Sin cambiar el comportamiento de :accept/:propose/:discard existentes.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.graph kimun.models kimun.rdf

## Done When

_Name the observable condition that makes the task complete._

Un test declara una odrl:Permission (assignee, action) y un def-projection cuya :edit-policy la referencia; el resultado de la decisión es el que la política dicta; la exportación RDF de una :edit-policy keyword produce una odrl:Policy; los tests existentes de edit-policy siguen verdes; bb lint verde.

FILE:instruccion
Cold-bundle de la tarea task-politicas-de-aceptacion-como-odrl-decision-35-sobre-estandares: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.graph kimun.models kimun.rdf

