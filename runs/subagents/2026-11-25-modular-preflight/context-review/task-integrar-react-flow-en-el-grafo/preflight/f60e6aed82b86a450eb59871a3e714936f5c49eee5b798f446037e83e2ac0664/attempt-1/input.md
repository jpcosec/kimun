FILE:desk/tasks/task-integrar-react-flow-en-el-grafo.md
---
sldb:
  by: agent
  at: '2026-11-25T05:37:09Z'
  authority: generated
  via: save_document_payload
id: task-integrar-react-flow-en-el-grafo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-migrar-navegacion-web-a-react-y-xstate
pills: []
files:
- prototypes/kimun-web/package.json
- prototypes/kimun-web/src/graph/toFlowElements.js
- prototypes/kimun-web/src/components/GraphCanvas.jsx
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Integrar React Flow en el grafo

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Integrar React Flow en el grafo

## Scope

_State what is in scope and what is out of scope._

En prototypes/kimun-web: reemplazar el grafo imperativo (src/graph.js) por dos modulos: (1) src/graph/toFlowElements.js (transformacion pura de demoNodes + descriptions + selectedId a {nodes, edges} de @xyflow/react con posiciones iniciales deterministas y exclusion de auto-enlaces) y (2) src/components/GraphCanvas.jsx (componente React Flow con seleccion de nodo, zoom y paneo). Fuera de alcance: backend MCP o estilos Astryx.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Instalar @xyflow/react en prototypes/kimun-web/package.json. 2. Implementar src/graph/toFlowElements.js puro y sus pruebas unitarias en src/graph/__tests__/toFlowElements.test.js. 3. Implementar src/components/GraphCanvas.jsx conectado a navigationMachine al seleccionar un nodo y retirar src/graph.js si queda sin consumidores. 4. Ejecutar npm test, npm run build y prueba Playwright de seleccion de nodo, apertura de documento, zoom y paneo.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test (incluyendo src/graph/__tests__/toFlowElements.test.js para los 8 nodos, aristas derivadas y nodo seleccionado)
- cd prototypes/kimun-web && npm run build
- Prueba Playwright verificando render de nodos/enlaces, click en nodo abriendo su documento y controles de zoom/paneo; evidencia en runs/subagents/YYYY-MM-DD-react-flow/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

El grafo usa @xyflow/react tras el adaptador puro toFlowElements.js, npm test y npm run build pasan en verde, y REPORT.md conserva la evidencia.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-integrar-react-flow-en-el-grafo: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

