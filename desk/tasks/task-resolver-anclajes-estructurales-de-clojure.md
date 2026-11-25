---
sldb:
  by: agent
  at: '2026-11-25T05:26:29Z'
  authority: generated
  via: save_document_payload
id: task-resolver-anclajes-estructurales-de-clojure
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Resolver anclajes estructurales de Clojure

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Resolver anclajes estructurales de Clojure

## Scope

_State what is in scope and what is out of scope._

Incorporar al pod Tree-sitter la gramática sogaiu fijada en Cargo.lock. Resolver defn de nivel superior por nombre en ruta .clj explícita con el contrato de rango existente.

## Implementation Path

_Outline the expected implementation route or affected surface._

Bloqueada hasta que el dueño resuelva GRAMATICA-CLJ en docs/v2/drafts/preguntas-abiertas.md y se registre su respuesta. Con el lector aprobado, resolver defn de nivel superior por nombre en un .clj explícito con el contrato de rango y huella de declared_anchors. Probar movimiento, edición del cuerpo, eliminación y duplicado.

## Validation

_List the checks required before this task can close._

- Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.

## Done When

_Name the observable condition that makes the task complete._

Se conserva evidencia de esta prueba: Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.
