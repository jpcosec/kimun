FILE:desk/tasks/task-autor-y-origen-de-cada-proposicion.md
---
sldb:
  by: agent
  at: '2026-11-28T08:58:25Z'
  authority: generated
  via: create_document
id: task-autor-y-origen-de-cada-proposicion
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

# Autor y origen de cada proposicion

## Rationale

_Explain why this task exists or the business driver behind it._

Principio 6 adoptado en docs/v2/principios.md: todo lo dicho es dicho por alguien; cada proposicion trae quien la dijo y como se supo (observada, declarada, propuesta, calculada). Hoy las proposiciones de kimun solo traen contexto y archivo:linea, y crear una relacion desde el grafo la escribe sin autor. Ademas la jerarquia por puntos debe mostrarse como calculada (decision de adaptacion en docs/v2/principios.md).

## Goal

_Describe the concrete result this task must produce._

Toda proposicion del grafo lleva :how (:declared, :observed, :proposed o :calculated) y :by (string o nil); las que escriben las entradas llevan autor explicito; view-data, about, about-path, resolve-ref de prop: y la web lo muestran; lo derivado de nombres con puntos (parent, grupos, ancestros de relacion) viene marcado como calculado.

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/surface/declare.cljc (lectura de metadatos y de readings), src/kimun/engine/session.cljc (asserts desde readings), src/kimun/kernel/db.cljc (guardar :how/:by, y en :also-at cuando la misma proposicion se declara dos veces), src/kimun/plugins/graph_db.cljc (metadata de aristas), src/kimun/plugins/views.cljc, src/kimun/plugins/sexpr_sdk.cljc (declare-add! con autor), prototypes/kimun-web/bridge/server.py (autor), prototypes/kimun-web/src (inspector del grafo, hover del documento, RelationDialog), sus tests. Fuera: Sosten.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Declaradas: una forma de primer nivel en kimun/*.clj es :how :declared; su :by sale de metadatos Clojure en la forma (^{:by "jp" :at "2026-11-28T10:00:00Z"} (rel a b)), y sin metadatos es nil (la web muestra 'sin autor'). 2) Observadas: las proposiciones que produce la funcion de un (reading ...) son :how :observed con :by "reading <archivo>:<linea>" (el autor de una accion es quien declaro la regla, principio 4). 3) Si la misma proposicion (mismo :id) llega dos veces, :also-at conserva cada aparicion con su :how y :by. 4) declare-add! acepta {:by s} y escribe la forma con ^{:by s :at <iso ahora>}; el bridge pone :by con KIMUN_AUTHOR si existe, si no con git config user.name del root, y si no con "kimun-web". 5) view-data: cada arista trae :how y :by; :parent de nodo y cada grupo traen :parent-how "calculated" / :how "calculated" cuando salen de puntos; :relation-ancestors va acompanado de :ancestors-how "calculated". 6) about/about-path/resolve-ref de prop: devuelven :how y :by. 7) Web: el inspector del grafo y el hover del documento muestran 'declarada por X', 'observada (lectura archivo:linea)' o 'calculada'; RelationDialog no manda autor (lo pone el bridge).

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.surface.declare-test 'kimun.kernel.db-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test 'kimun.plugins.graph-db-test) (let [r (t/run-tests 'kimun.surface.declare-test 'kimun.kernel.db-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test 'kimun.plugins.graph-db-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Tests Clojure: una forma con metadatos da :by y :how :declared; sin metadatos :by nil; una lectura da :observed con su archivo:linea; declare-add! con :by escribe los metadatos y la proposicion los trae; view-data marca grupos y parents por puntos como calculados. Test del bridge: crear una relacion deja ^{:by ...} en el archivo. e2e: el inspector muestra el autor de la relacion creada.

FILE:instruccion
Cold-bundle de la tarea task-autor-y-origen-de-cada-proposicion: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.surface.declare-test 'kimun.kernel.db-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test 'kimun.plugins.graph-db-test) (let [r (t/run-tests 'kimun.surface.declare-test 'kimun.kernel.db-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test 'kimun.plugins.graph-db-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

