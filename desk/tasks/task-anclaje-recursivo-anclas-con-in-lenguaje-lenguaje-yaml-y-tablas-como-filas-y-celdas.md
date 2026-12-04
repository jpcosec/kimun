---
sldb:
  by: agent
  at: '2026-12-04T17:55:43Z'
  authority: generated
  via: save_document_payload
id: task-anclaje-recursivo-anclas-con-in-lenguaje-lenguaje-yaml-y-tablas-como-filas-y-celdas
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- 4573e61a
- b8e98f58
- test/kimun/kernel/anchoring/recursive_test.cljc
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Anclaje recursivo: anclas con {:in lenguaje}, lenguaje YAML y tablas como filas y celdas

## Rationale

_Explain why this task exists or the business driver behind it._

JP 2026-12-04: el AST es recursivo (Markdown → bloque Python → docstring → Markdown…) y la profundidad la declara cada caso o modelo; :opaque es una elección válida, no un límite (docs/v2/01 §4 principio 7, docs/v2/04 §7.1).

## Goal

_Describe the concrete result this task must produce._

Un (at …) puede bajar a un bloque con {:in <lenguaje>} sin límite de niveles; frontmatter y .yaml anclables por clave; tablas Markdown anclables por fila y celda y legibles por (reading …) como :tables.

## Scope

_State what is in scope and what is out of scope._

language.cljc :content; declared.cljc parte el localizador en {:in}; lib/yaml/anchors, lib/markdown/tables; pod con tree-sitter-yaml; export RDF de anclas anidadas. Fuera: oa:refinedBy, generate/typing sobre anclas anidadas, candidatos por hash bajo el primer nivel, injections.scm.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

4573e61a en main con bb test verde (737 tests, 0 fallas) y test/kimun/kernel/anchoring/recursive_test.cljc.
