FILE:desk/tasks/task-unificar-superficie-s-expressions-en-cli-mcp-http-y-servicio-de-autoria.md
---
sldb:
  by: agent
  at: '2026-11-27T19:44:48Z'
  authority: generated
  via: create_document
id: task-unificar-superficie-s-expressions-en-cli-mcp-http-y-servicio-de-autoria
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

# Unificar superficie S-expressions en CLI MCP HTTP y servicio de autoria

## Rationale

_Explain why this task exists or the business driver behind it._

Unificar todas las operaciones de Kimun como primitivas S-expression y exponerlas via CLI, MCP y HTTP con servicio de autoria por bloques

## Goal

_Describe the concrete result this task must produce._

Exponer todas las capacidades de Kimun (archivos, anclajes, tipado universal, compactacion AST, grafo BD, recetas y autoria por bloques) como primitivas S-expression en kimun.engine.session, CLI, MCP y HTTP

## Scope

_State what is in scope and what is out of scope._

src/kimun/engine/session.cljc, src/kimun/plugins/{authoring,sexpr_sdk,core_plugins}.cljc, src/kimun/cli/repl.cljc, src/kimun/surface/{mcp,http/routes,http/views}.cljc, prototypes/kimun-web/bridge/*

## Implementation Path

_Outline the expected implementation route or affected surface._

Inyectar SDK S-expr y autoria por bloques desde Ring 3 hacia kimun.engine.session sin romper anillos; agregar --stdin/-f en eval y endpoints /api/{catalog,eval,graph,types,plugins,author/*} en HTTP y bridge Python

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- python3 -m unittest discover -s prototypes/kimun-web/bridge/tests -v

## Done When

_Name the observable condition that makes the task complete._

bb lint, suite relevante en bb test y unittest de prototypes/kimun-web/bridge/tests en verde

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-unificar-superficie-s-expressions-en-cli-mcp-http-y-servicio-de-autoria: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

