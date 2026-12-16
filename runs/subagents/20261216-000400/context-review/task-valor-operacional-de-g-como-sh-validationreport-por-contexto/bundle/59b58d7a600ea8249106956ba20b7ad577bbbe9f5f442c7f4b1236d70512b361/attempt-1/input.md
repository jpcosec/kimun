FILE:desk/tasks/task-valor-operacional-de-g-como-sh-validationreport-por-contexto.md
---
sldb:
  by: agent
  at: '2026-12-16T00:00:45Z'
  authority: generated
  via: create_document
id: task-valor-operacional-de-g-como-sh-validationreport-por-contexto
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

# Valor operacional de G como sh:ValidationReport por contexto

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-15: TRUE/FALSE/UNKNOWN existe como índice derivado por (hecho, contexto), nunca escrito por un actor, expresado con SHACL ya enviado (vocab.sh) y pySHACL (fila 6 ratificada).

## Goal

_Describe the concrete result this task must produce._

Una consulta SDK (operational-value fact {:context c}) calcula el sh:ValidationReport del contexto y responde :true (sh:conforms y alguna forma cubre el hecho), :false (un sh:ValidationResult con sh:Violation sobre el hecho) o :unknown (ninguna forma lo cubre); el resultado es :how :calculated y nunca se escribe como afirmación.

## Scope

_State what is in scope and what is out of scope._

components/rdf (validación SHACL existente), components/ops/src/kimun/ops/sdk (op nueva + catálogo), tests con formas fixture; docs/v2/drafts/preguntas-abiertas.md fila D-G-operacional.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf kimun.ops

## Done When

_Name the observable condition that makes the task complete._

Tests con un contexto con forma que valida, otra que viola y un hecho sin forma dan :true, :false y :unknown respectivamente; la op no agrega proposiciones al db; bb lint y tests de kimun.rdf y kimun.ops verdes.

FILE:instruccion
Cold-bundle de la tarea task-valor-operacional-de-g-como-sh-validationreport-por-contexto: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.rdf kimun.ops

