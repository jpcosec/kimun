FILE:desk/tasks/task-web-notaciones-migradas-de-graph-ui.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:16Z'
  authority: generated
  via: save_document_payload
id: task-web-notaciones-migradas-de-graph-ui
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-notaciones-de-specir-en-kimun
- task-web-vista-de-grafo-por-foco
- task-exportar-vista-a-spec-de-specir
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Web notaciones migradas de graph_ui

## Rationale

_Explain why this task exists or the business driver behind it._

graph_ui ya dibuja las notaciones de §11 con modulos puros probados (/home/jp/proyectos/SLDB_1/UIs/graph_ui/frontends/mindmap/views/specs/notation/*.mjs, tests en /home/jp/proyectos/SLDB_1/UIs/graph_ui/tests/mindmap-notation*.test.mjs). El dueno pidio migrarlo, no rehacerlo (docs/v2/drafts/diseno-vistas-y-grafo.md §1 y §3.3).

## Goal

_Describe the concrete result this task must produce._

kimun-web incorpora los modulos de dibujo de notaciones de graph_ui (notation.mjs, notation-layout.mjs, notation-svg.mjs, notation-style.mjs, notation-draw.mjs, notation-swimlanes.mjs, notation-deployment.mjs y notation.css) y una vista 'notation' que dibuja la salida de /api/view con la notacion elegida (selector con las diez de /api/notations), con descarga del spec YAML de specIR (/api/view/export) y del SVG.

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/src/notation/ (copias de los modulos, con su origen anotado en un comentario de cabecera), sus tests portados a vitest, src/views/NotationView.jsx, src/services/kimunClient.js, el boton 'Ver como notacion' en GraphView, una e2e. Fuera: editar diagramas.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Copiar los .mjs y el css; resolver dependencias (elkjs ya o agregarlo; el worker de ELK de vendor/ si lo usan); adaptar solo imports. 2) Portar los tests node:test a vitest sin cambiar sus aserciones. 3) Leer notation-view.js de graph_ui (htm) y reescribir su integracion como componente React NotationView que llama a la funcion de escena/layout y monta el SVG. 4) Clic en un nodo del SVG abre su ref con RefLink (las refs vienen en nodes[].doc o id). 5) Botones: descargar SVG y descargar spec YAML. 6) Si la notacion no aplica (error notation/*) mostrar el mensaje tipado. DECISIONES (preflight-1): /api/notations devuelve [{id, title, diagram_type}]. El cliente agrega notations(), renderView(spec, notation) y exportSpec(spec, notation). El ref de un nodo es nodes[].id. Los errores son el envelope de error, mostrado en un aviso Astryx dentro de la vista. Una sola e2e e2e/notation.spec.js con dos tests: statechart y hierarchy. elkjs como dependencia npm usando elk.bundled.js, sin el worker de vendor/. Se portan tres archivos de tests de /home/jp/proyectos/SLDB_1/UIs/graph_ui/tests/: mindmap-notation.test.mjs, mindmap-notation-layout.test.mjs y mindmap-notation-style.test.mjs.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Los tests portados de graph_ui pasan en vitest; una e2e abre una vista con notacion statechart y otra con hierarchy y encuentra los rotulos de los nodos en el SVG; la descarga del YAML devuelve texto con type:.

FILE:instruccion
Cold-bundle de la tarea task-web-notaciones-migradas-de-graph-ui: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

