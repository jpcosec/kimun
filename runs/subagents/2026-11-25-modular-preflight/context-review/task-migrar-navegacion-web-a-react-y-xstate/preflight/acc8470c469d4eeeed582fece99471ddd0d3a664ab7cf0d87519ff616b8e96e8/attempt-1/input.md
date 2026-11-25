FILE:desk/tasks/task-migrar-navegacion-web-a-react-y-xstate.md
---
sldb:
  by: agent
  at: '2026-11-25T05:36:58Z'
  authority: generated
  via: save_document_payload
id: task-migrar-navegacion-web-a-react-y-xstate
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- prototypes/kimun-web/package.json
- prototypes/kimun-web/src/state/navigationMachine.js
- prototypes/kimun-web/src/storage/workspaceStore.js
- prototypes/kimun-web/src/components/AppShell.jsx
- prototypes/kimun-web/src/components/ProseMirrorHost.jsx
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Migrar navegación web a React y XState

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Migrar navegación web a React y XState

## Scope

_State what is in scope and what is out of scope._

En prototypes/kimun-web: configurar Vitest (npm test) y migrar el shell imperativo (src/app.js, src/layout.js) a modulos desacoplados: (1) src/state/navigationMachine.js (maquina pura XState v5 sin DOM para selectedNodeId, workspaceView graph|anchors|compositions, documentTab document|history, activeAnchorId, activeRecipeId, sidebarOpen, mobileView), (2) src/storage/workspaceStore.js (adaptador puro de localStorage conservando las claves exactas kimun:demo:2:<id>:draft y kimun:demo:2:<id>:versions), y (3) componentes React delgados en src/components/ con ProseMirrorHost.jsx aislando src/editor.js. Fuera de alcance: cambiar canvas por React Flow o tokens Astryx.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Agregar react, react-dom, xstate, @xstate/react y vitest (mas jsdom/@testing-library/react) en prototypes/kimun-web/package.json con script test: vitest run. 2. Extraer src/storage/workspaceStore.js y src/state/navigationMachine.js como modulos puros sin acceso directo al DOM. 3. Montar componentes React modulares (AppShell, ExplorerSidebar, DocumentPane, ProseMirrorHost, HistoryPanel, AnchorsWorkbench, CompositionsWorkbench) conectados al actor XState y sincronizados con location.hash. 4. Escribir tests unitarios de la maquina XState y de compatibilidad de localStorage preexistente, mas verificacion Playwright y npm run build.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test (Vitest: transiciones XState explorer/link/composicion->anclaje y lectura/edicion/recarga de borradores y versiones previas bajo kimun:demo:2:*)
- cd prototypes/kimun-web && npm run build
- Recorrido automatizado Playwright abriendo documento, siguiendo enlace, abriendo composicion y volviendo al anclaje de origen; evidencia en runs/subagents/YYYY-MM-DD-react-xstate/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

prototypes/kimun-web compila con npm run build, npm test pasa en verde cubriendo navigationMachine y workspaceStore en modulos separados, y REPORT.md registra las salidas de Vitest, build y Playwright.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-migrar-navegacion-web-a-react-y-xstate: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

