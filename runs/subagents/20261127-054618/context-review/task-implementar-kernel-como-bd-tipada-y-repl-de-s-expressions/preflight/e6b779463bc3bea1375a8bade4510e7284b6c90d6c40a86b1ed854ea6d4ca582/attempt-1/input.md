FILE:desk/tasks/task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions.md
---
sldb:
  by: agent
  at: '2026-11-27T05:44:45Z'
  authority: generated
  via: save_document_payload
id: task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/arquitectura-anillos-plugins.md
depends_on: []
pills: []
files:
- src/kimun/kernel/types.cljc
- src/kimun/kernel/db.cljc
- src/kimun/kernel/repl.cljc
- src/kimun/engine/session.cljc
- src/kimun/surface/declare.cljc
- test/kimun/kernel/db_test.cljc
- test/kimun/kernel/repl_test.cljc
- test/kimun/engine/session_test.cljc
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-declaration-files-cannot-share-helper-functions.md
---

# Implementar kernel como BD tipada y REPL de S-expressions

## Rationale

_Explain why this task exists or the business driver behind it._

Tratar el conocimiento en el nucleo como base de datos tipada y REPL Clojure de S-expressions capaz de crear estructuras, plugins y comandos hacia afuera, y permitir compartir helpers def/defn entre declaraciones gobernadas.

## Goal

_Describe the concrete result this task must produce._

Agregar kimun.kernel.{types,db,repl} puros en anillo 0, kimun.engine.session en anillo 2 para sesion REPL viva con sci, y extender kimun.surface.declare para exportar def/defn compartibles y formas def-type, type-of, def-plugin y def-command.

## Scope

_State what is in scope and what is out of scope._

src/kimun/kernel/{types,db,repl}.cljc, src/kimun/engine/session.cljc, src/kimun/surface/declare.cljc, y pruebas en test/kimun/kernel/{db,repl}_test.cljc y test/kimun/engine/session_test.cljc.

## Implementation Path

_Outline the expected implementation route or affected surface._

Crear kernel.types (tipos de nodo, jerarquia por puntos, validacion de esquemas), kernel.db (empty-db, transact con :def-relation/:assert/:def-type/:bind-type/:def-plugin/:def-command y consultas terms/about/about-path/typed-nodes/q/summary incluyendo consulta por {:proposition id}), y kernel.repl (eval-form puro sobre S-expressions). En surface.declare exportar vars def/defn hacia contextos que hacen :require y capturar definiciones de tipos/plugins/comandos en datos/metadatos. En engine.session (open, eval!) mantener el REPL vivo con sci + kernel.db.

## Validation

_List the checks required before this task can close._

- bb lint limpio en anillo 0..2 sin #? ni atom globales en kernel
- Tests dirigidos de kernel.db, kernel.repl, engine.session, surface.declare y sharing de helpers defn entre archivos verdes con KIMUN_POD

## Done When

_Name the observable condition that makes the task complete._

Un S-expr en engine.session puede definir relaciones, tipos y comandos de plugin, consultar proposiciones (incluida {:proposition id}) y los archivos de declaracion comparten funciones defn.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

