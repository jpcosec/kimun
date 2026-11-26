FILE:desk/tasks/task-resolver-anclajes-estructurales-de-clojure.md
---
sldb:
  by: agent
  at: '2026-11-26T18:11:28Z'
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

Permitir que Documento y Anchorings encuentren el rango de una definición Clojure tras moverla o editarla, usando la misma infraestructura Tree-sitter que Markdown y Python.

## Goal

_Describe the concrete result this task must produce._

Resolver anclajes estructurales de Clojure

## Scope

_State what is in scope and what is out of scope._

GRAMATICA-CLJ resuelta en 19a4e4f1. Añadir al pod la gramática Tree-sitter de Clojure fijada en Cargo.lock. Resolver defn, defn- y defmacro de nivel superior en .clj y .cljc por nombre dentro de una ruta explícita. Conservar el contrato de rangos [start,end) y huellas de declare anchors.

## Implementation Path

_Outline the expected implementation route or affected surface._

Agregar tree-sitter-clojure =0.1.0 en pods/treesitter/Cargo.toml y fijarlo en Cargo.lock. Reusar parse-lang y declarar el lenguaje clojure. En clojure_anchors.cljc seleccionar formas directas del árbol raíz (defn, defn-, defmacro, nombre con metadatos opcionales); excluir formas anidadas, descartadas o citadas. Integrar (at "src/foo.clj" {:defn "nombre"}), con mapa de clave única y nombre no vacío. Aceptar rutas de archivo .clj y .cljc confinadas al proyecto. Usar la comparación Git de declare anchors --since y canon/digest sobre el texto exacto de la definición. Probar movimiento, edición, borrado, duplicado y exclusiones. Compilar el pod local del worktree y pasar su ruta a KIMUN_POD bajo flock /tmp/kimun-bb.lock y memcap 3. Registrar resultados en runs/subagents/2026-11-26-clojure-anchors/REPORT.md.

## Validation

_List the checks required before this task can close._

- Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.

## Done When

_Name the observable condition that makes the task complete._

Se conserva evidencia de esta prueba: Mover, editar, borrar y duplicar una definición y verificar rango, huella, ausencia y ambigüedad respectivamente.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-resolver-anclajes-estructurales-de-clojure: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

