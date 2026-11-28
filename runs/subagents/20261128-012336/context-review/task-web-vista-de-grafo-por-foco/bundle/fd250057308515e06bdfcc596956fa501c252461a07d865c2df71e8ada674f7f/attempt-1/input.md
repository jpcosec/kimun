FILE:desk/tasks/task-web-vista-de-grafo-por-foco.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:14Z'
  authority: generated
  via: save_document_payload
id: task-web-vista-de-grafo-por-foco
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-vistas-como-query-con-jerarquia
- task-web-navegacion-por-referencias
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Web vista de grafo por foco

## Rationale

_Explain why this task exists or the business driver behind it._

El grafo entero no se lee; una persona parte de algo concreto y mira su vecindad o una query, agrupada por jerarquia (docs/v2/drafts/diseno-vistas-y-grafo.md §2 y §3.3).

## Goal

_Describe the concrete result this task must produce._

Una vista 'graph' que recibe una ref (foco) o una vista declarada, pide /api/view y dibuja con React Flow los nodos agrupados por :parent (nodos compuestos), con controles de profundidad, direccion, filtro de relaciones y tipos, y un campo de query Datalog; clic en nodo selecciona y muestra RefLink con acciones abrir aqui/al lado; doble clic re-centra el foco.

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/src/views/GraphView.jsx (nueva, reemplaza GraphWorkspace.jsx), src/graph/ (adaptar toFlowElements para grupos y layout con elkjs o dagre en capas, sin carriles por tipo), src/services/kimunClient.js (viewData), tests vitest de la transformacion, e2e/graph-and-catalog.spec.js adaptada. Fuera: notaciones (otra tarea).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) viewData(spec) en el cliente -> POST /api/view. 2) toFlowElements: :groups y :parent -> nodos padre de React Flow (parentId, extent parent) y layout jerarquico con elkjs (layered, hierarchyHandling INCLUDE_CHILDREN); aristas con rotulo de relacion y color por relacion raiz. 3) Panel de controles: profundidad 1-4, direccion, relaciones (multi-select de las presentes), tipos, query Datalog con boton Ejecutar, aviso si :truncated. 4) Selector de vistas declaradas (GET /api/views). 5) Registrar la vista con accepts para cualquier ref. DECISIONES (preflight-1): El spec y la respuesta de /api/view son los de task-vistas-como-query-con-jerarquia (ya integrada): leer el codigo y sus tests. Se usa elkjs (dependencia npm, elk.bundled.js, sin worker), no dagre. Las listas de relaciones y tipos salen de las aristas y nodos devueltos. La relacion raiz es el primer segmento antes de '.'. GraphWorkspace.jsx se elimina y su ruta pasa a la vista 'graph' del registro de vistas creado por task-web-navegacion-por-referencias. La e2e usa el proyecto temporal de e2e/support/tempProject.js, extendido con las relaciones que hagan falta.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Una e2e abre la vista de grafo con foco en un termino del proyecto temporal, cambia la profundidad y ve mas nodos, hace doble clic en un vecino y el foco y la URL cambian; tests de toFlowElements cubren grupos anidados.

FILE:instruccion
Cold-bundle de la tarea task-web-vista-de-grafo-por-foco: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

