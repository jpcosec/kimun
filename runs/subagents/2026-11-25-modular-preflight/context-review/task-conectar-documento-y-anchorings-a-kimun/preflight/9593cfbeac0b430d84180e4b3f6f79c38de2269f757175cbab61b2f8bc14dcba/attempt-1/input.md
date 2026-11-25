FILE:desk/tasks/task-conectar-documento-y-anchorings-a-kimun.md
---
sldb:
  by: agent
  at: '2026-11-25T05:37:40Z'
  authority: generated
  via: save_document_payload
id: task-conectar-documento-y-anchorings-a-kimun
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-aplicar-astryx-y-mostrar-codigo
pills: []
files:
- src/kimun/surface/declared_anchors.cljc
- test/kimun/surface/declared_anchors_test.cljc
- prototypes/kimun-web/bridge/path_guard.py
- prototypes/kimun-web/bridge/mcp_client.py
- prototypes/kimun-web/bridge/server.py
- prototypes/kimun-web/src/adapters/kimunBridgeDataSource.js
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Conectar Documento y Anchorings a Kimun

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Conectar Documento y Anchorings a Kimun

## Scope

_State what is in scope and what is out of scope._

Conectar las vistas Documento y Anchorings de prototypes/kimun-web a archivos reales del proyecto de forma modular: (1) en Clojure (src/kimun/surface/declared_anchors.cljc), incluir :lines [start end] en anclajes Markdown resueltos y candidatos pasando :spans (capture/aligned-spans text); (2) en Python (prototypes/kimun-web/bridge/), crear modulos separados path_guard.py (confinamiento estricto al root del proyecto, rechazando .., absolutas, symlinks que escapan, .git y .kimun), mcp_client.py (cliente JSON-RPC persistente sobre bin/kimun mcp) y server.py (HTTP JSON de solo lectura); (3) en el frontend, crear el puerto src/adapters/{demoDataSource,kimunBridgeDataSource}.js sin acoplar fetch a los componentes. Para .clj se usa lectura de fuente y anclaje de archivo entero (at "ruta.clj"); los anclajes estructurales defn quedan en task-resolver-anclajes-estructurales-de-clojure.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Actualizar kimun.surface.declared-anchors para emitir :lines con capture/aligned-spans y agregar tests en test/kimun/surface/declared_anchors_test.cljc (correr bajo flock /tmp/kimun-bb.lock y memcap 3). 2. Implementar prototypes/kimun-web/bridge/{path_guard.py,mcp_client.py,server.py} y tests automatizados en prototypes/kimun-web/bridge/tests/test_bridge.py. 3. Implementar src/adapters/{demoDataSource,kimunBridgeDataSource}.js con tests unitarios en Vitest y conectar AppShell/AnchorsWorkbench para abrir .md y .clj reales, resaltar :lines de un anclaje resuelto y mostrar estado sin coincidencia (:unresolved/:missing).

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb test (incluyendo declared_anchors_test con :lines), bb lint y bb oracle
- python3 -m unittest discover -s prototypes/kimun-web/bridge/tests -p 'test_*.py' (persistencia kimun mcp, .md resuelto con :lines, anclaje sin coincidencia, lectura .clj y rechazo de escape de rutas)
- cd prototypes/kimun-web && npm test && npm run build; evidencia en runs/subagents/YYYY-MM-DD-conectar-anchorings/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

Clojure emite :lines en declared_anchors, el bridge Python y el adaptador JS pasan sus suites de tests automatizados (bb test, unittest, npm test, npm run build) y REPORT.md documenta la corrida.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-conectar-documento-y-anchorings-a-kimun: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

