FILE:desk/tasks/task-legibilidad-del-grafo-por-foco.md
---
sldb:
  by: agent
  at: '2026-11-28T03:04:05Z'
  authority: generated
  via: create_document
id: task-legibilidad-del-grafo-por-foco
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

# Legibilidad del grafo por foco

## Rationale

_Explain why this task exists or the business driver behind it._

Sobre el repo real, la vista de grafo con foco kimun.kernel.db y profundidad 2 devuelve 102 nodos y 534 aristas y no se lee (runs/subagents/2026-11-28-task-web-vista-de-grafo-por-foco/graph-real-repo-namespace.png). view-data devuelve todas las aristas entre los nodos conservados, y la web dibuja las aristas de centro a borde sin seguir las rutas de ELK. El dueno pidio 'grafos ordenados' y dijo que 'un grafo dificil de leer es un grafo donde las fronteras estan mal puestas' (docs/v2/drafts/sesion-2026-11-15.md §3; docs/v2/drafts/diseno-vistas-y-grafo.md §1 y §2).

## Goal

_Describe the concrete result this task must produce._

Una vecindad se lee: por defecto view-data con :focus devuelve solo las aristas de recorrido (las que unen nodos a distancias consecutivas del foco) y cuenta las ocultas; la opcion :edges "all" devuelve todas como hoy. La web dibuja cada arista por la ruta que calcula ELK, atenua las que no tocan el nodo seleccionado (o el foco), agrupa abanicos grandes en un nodo '+N' expandible y ofrece un interruptor 'Todas las aristas'.

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/plugins/views.cljc y test/kimun/plugins/views_test.cljc; prototypes/kimun-web/bridge/server.py (lista blanca del spec: agregar edges) y su test; prototypes/kimun-web/src/graph/toFlowElements.js y sus tests; prototypes/kimun-web/src/components/GraphCanvas.jsx (tipo de arista con puntos); prototypes/kimun-web/src/views/GraphView.jsx; e2e/graph-and-catalog.spec.js y e2e/support/tempProject.js. Fuera: query y hierarchy (no cambian), notaciones.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) views.cljc: en modo :focus calcular la distancia de cada nodo al foco (ya existe el BFS) y conservar solo aristas con |dist(a)-dist(b)| = 1; nueva clave de spec :edges con valores "tree" (defecto en :focus) y "all"; agregar a la salida :hidden-edges (conteo). En :query y :hierarchy no cambia nada. Validar :edges en check-view-spec (kernel/db.cljc) si los specs declarados lo usan. 2) Bridge: aceptar edges en la lista blanca. 3) toFlowElements: pedir a ELK las rutas (edge sections con startPoint, bendPoints, endPoint en coordenadas absolutas teniendo en cuenta los contenedores) y pasarlas en edge.data.points; GraphCanvas dibuja un tipo de arista 'routed' con un path por esos puntos (con fallback al actual si no hay puntos). 4) Atenuar (opacidad 0.15) aristas que no inciden en el nodo seleccionado, o en el foco si no hay seleccion. 5) Abanicos: si un nodo tiene mas de 12 vecinos hoja (sin otras aristas en la vista) por la misma relacion, reemplazarlos por un nodo '+N <relacion>' que al hacer clic se expande (estado local); umbral como constante exportada. 6) Interruptor 'Todas las aristas' en los controles que manda edges=all. 7) Mostrar 'N aristas ocultas' cuando hidden-edges > 0.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

views_test prueba que con :focus y profundidad 2 sobre un grafo con aristas laterales se devuelven solo las de recorrido y :hidden-edges las cuenta, y que :edges "all" devuelve todas; tests de toFlowElements prueban puntos de ruta y la agregacion de abanicos; una e2e prueba el interruptor; una captura del repo real con foco kimun.kernel.db y profundidad 2 se guarda en el run dir y el conteo de aristas visibles baja respecto de 534.

FILE:instruccion
Cold-bundle de la tarea task-legibilidad-del-grafo-por-foco: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

