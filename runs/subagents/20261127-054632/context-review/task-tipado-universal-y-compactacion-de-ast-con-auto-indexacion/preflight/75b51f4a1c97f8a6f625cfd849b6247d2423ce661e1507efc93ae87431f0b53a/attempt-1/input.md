FILE:desk/tasks/task-tipado-universal-y-compactacion-de-ast-con-auto-indexacion.md
---
sldb:
  by: agent
  at: '2026-11-27T05:45:07Z'
  authority: generated
  via: save_document_payload
id: task-tipado-universal-y-compactacion-de-ast-con-auto-indexacion
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/arquitectura-anillos-plugins.md
depends_on:
- task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli
- task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions
pills: []
files:
- src/kimun/surface/markdown/cst.cljc
- src/kimun/surface/clojure_anchors.cljc
- src/kimun/surface/declared_anchors.cljc
- src/kimun/surface/reading.cljc
- src/kimun/engine/ast_compact.cljc
- src/kimun/plugins/typing.cljc
- kimun/architecture.clj
- test/kimun/surface/markdown/frontmatter_test.cljc
- test/kimun/surface/clojure_anchors_test.cljc
- test/kimun/engine/ast_compact_test.cljc
- test/kimun/plugins/typing_test.cljc
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-tags-on-any-node-code-nodes-and-kimun-indexing-itself.md
---

# Tipado universal y compactacion de AST con auto-indexacion

## Rationale

_Explain why this task exists or the business driver behind it._

Permitir tipar documentos, secciones, rangos/frases, codigo Clojure y docstrings (sesion-2026-11-27.md), evitar crecimiento excesivo del AST mediante compactacion e inferencia de estructuras, corregir lectura de frontmatter con lineas en blanco e indexar el propio codigo de Kimun.

## Goal

_Describe the concrete result this task must produce._

Extender frontmatter en cst.cljc, soportar anclas Clojure :def/:ns/:docstring/:ns-docstring + code-outline y lectura :code en reading.cljc, implementar engine.ast_compact y plugins.typing, y agregar kimun/architecture.clj.

## Scope

_State what is in scope and what is out of scope._

src/kimun/surface/markdown/cst.cljc, src/kimun/surface/clojure_anchors.cljc, src/kimun/surface/declared_anchors.cljc, src/kimun/surface/reading.cljc, src/kimun/engine/ast_compact.cljc, src/kimun/plugins/typing.cljc, kimun/architecture.clj y sus pruebas.

## Implementation Path

_Outline the expected implementation route or affected surface._

Arreglar frontmatter-end en cst.cljc cuando hay lineas en blanco antes de ---. En clojure_anchors.cljc y declared_anchors.cljc resolver {:def name}, {:ns name}, {:docstring name}, {:ns-docstring name} y exponer code-outline; en reading.cljc poblar :code al leer .clj/.cljc. Crear engine.ast_compact (compact-ast, infer-structure, cluster-structures) y plugins.typing (validate sobre documentos, secciones, spans, codigo y docstrings). Agregar kimun/architecture.clj que lee src/kimun/**/*.cljc y tipa docstrings del nucleo.

## Validation

_List the checks required before this task can close._

- bb lint limpio con anillos 0..4
- Tests dirigidos de frontmatter_test, clojure_anchors_test, ast_compact_test y typing_test (incluyendo kimun/architecture.clj sobre src/kimun/) verdes con KIMUN_POD

## Done When

_Name the observable condition that makes the task complete._

Frontmatter con linea en blanco parsea bien, docstrings y definiciones Clojure se anclan y tipan, compact-ast comprime bloques homogeneos e infiere estructura, y declare read lee kimun/architecture.clj.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-tipado-universal-y-compactacion-de-ast-con-auto-indexacion: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

