FILE:desk/tasks/task-reconstruir-kimun-web-con-astryx-templates-grafo-real-autoria-y-repl.md
---
sldb:
  by: agent
  at: '2026-11-27T20:03:21Z'
  authority: generated
  via: create_document
id: task-reconstruir-kimun-web-con-astryx-templates-grafo-real-autoria-y-repl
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

# Reconstruir kimun-web con Astryx templates grafo real autoria y REPL

## Rationale

_Explain why this task exists or the business driver behind it._

Reemplazar la demo Markdown/localStorage obsoleta por una interfaz real sobre Astryx conectada al kernel DB, grafo, autoria por bloques y REPL S-expr

## Goal

_Describe the concrete result this task must produce._

Construir kimun-web usando @astryxdesign/core, @astryxdesign/richtext y sus templates oficiales (shell-nav, ide, canvas-editor, editor, table-inbox) contra el servicio real /api/*

## Scope

_State what is in scope and what is out of scope._

prototypes/kimun-web/**

## Implementation Path

_Outline the expected implementation route or affected surface._

Instalar paquetes Astryx 0.7.17 con Plain CSS layers, eliminar demo localStorage/ProseMirror, implementar cliente /api/* y servicio de autoria, vistas IDE+REPL, Grafo BD, Autoria por bloques y Catalogo, mas tests Vitest y Playwright E2E

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test && npm run build && npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

npm test, npm run build y npm run test:e2e en verde, mas smoke check contra el propio repo de Kimun

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-reconstruir-kimun-web-con-astryx-templates-grafo-real-autoria-y-repl: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

