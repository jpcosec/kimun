FILE:desk/tasks/task-resolver-anclajes-estructurales-de-clojure.md
---
sldb:
  by: agent
  at: '2026-11-26T18:10:38Z'
  authority: generated
  via: save_document_payload
id: task-resolver-anclajes-estructurales-de-clojure
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-open-owner-decisions-that-hold-work
pills: []
files:
- src/kimun/surface/clojure_anchors.cljc
- src/kimun/surface/declared_anchors.cljc
- test/kimun/surface/clojure_anchors_test.cljc
pointers: []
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

GRAMATICA-CLJ resuelta en 19a4e4f1. Añadir al pod la gramática Tree-sitter de Clojure fijada en Cargo.lock. Resolver defn, defn- y defmacro de nivel superior en .clj y .cljc por nombre dentro de una ruta explícita. Conservar el contrato de rangos [start,end) y huellas de declare anchors.

## Implementation Path

_Outline the expected implementation route or affected surface._

Exponer el parseo Clojure en el pod. Agregar clojure_anchors.cljc para seleccionar definiciones de nivel superior e integrar en declared_anchors.cljc una forma (at "src/foo.clj" {:defn "nombre"}). Las coincidencias múltiples se reportan como ambiguas. Usar Git como fuente del antes para --since y el hash canónico del texto de la definición. Probar .clj/.cljc, cambio de posición, cambios de cuerpo, borrado y duplicado; compilar el pod y ejecutar pruebas dirigidas bajo flock y memcap. Registrar evidencia en runs/subagents/.

## Validation

_List the checks required before this task can close._

- Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.

## Done When

_Name the observable condition that makes the task complete._

Se conserva evidencia de esta prueba: Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-resolver-anclajes-estructurales-de-clojure: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

