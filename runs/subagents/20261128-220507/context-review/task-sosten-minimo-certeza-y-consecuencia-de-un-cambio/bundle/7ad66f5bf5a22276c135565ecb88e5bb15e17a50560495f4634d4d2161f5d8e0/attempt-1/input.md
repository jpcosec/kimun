FILE:desk/tasks/task-sosten-minimo-certeza-y-consecuencia-de-un-cambio.md
---
sldb:
  by: agent
  at: '2026-11-28T22:04:02Z'
  authority: generated
  via: create_document
id: task-sosten-minimo-certeza-y-consecuencia-de-un-cambio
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
from_drawer: desk/drawer/tasks/task-sosten-bajar-la-consecuencia-de-un-cambio-por-las-relaciones.md
---

# Sosten minimo: certeza y consecuencia de un cambio

## Rationale

_Explain why this task exists or the business driver behind it._

Principio 7 adoptado en docs/v2/principios.md: saber algo es poder sostenerlo; cuando un ancla cambia la consecuencia baja por las relaciones y no se lo lleva todo; lo sabido no es vigente o caido. El minimo viable esta escrito en /home/jp/proyectos/SLDB_1/sldb/docs/spec/mecanismos/cambio-y-certeza.md: estados firme/movido/suelto calculados, consecuencia por caminos, certeza de una zona como cuenta, revisar = anclar de nuevo con motivo. Es el modulo Sosten de ~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modulos.md, que no existe en kimun.

## Goal

_Describe the concrete result this task must produce._

kimun calcula, sin guardar nada, la certeza de cada nodo que se apoya en anclas (firme: todos sus apoyos iguales; movido: alguno cambio o falta y otro sigue igual; suelto: ninguno sigue igual) y la consecuencia de un cambio (los nodos con camino desde un nodo cuyo apoyo cambio); toda vista trae la cuenta de su zona; re-anclar se declara con motivo; la web lo muestra.

## Scope

_State what is in scope and what is out of scope._

Dentro: un namespace nuevo kimun.plugins.support (src/kimun/plugins/support.cljc) y test/kimun/plugins/support_test.cljc; src/kimun/plugins/views.cljc (certeza por nodo y cuenta de zona en view-data); src/kimun/plugins/sexpr_sdk.cljc (operaciones certainty, consequences y reanchor!, con catalogo); src/kimun/surface/declare.cljc solo para aceptar :reason en los metadatos de una forma; prototypes/kimun-web/bridge/server.py (GET /api/certainty, GET /api/consequences, POST /api/reanchor) y sus tests; prototypes/kimun-web/src (color por certeza en el grafo, cuenta en el resumen Mire, panel Consecuencias en el inspector, dialogo Anclar de nuevo en DocumentView) con vitest y una e2e. Fuera: que algo corra solo (hooks), guardar cambios con fecha, pesos por relacion, limpiar.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Apoyos (minimo del spec: solo anclas): los apoyos de un nodo X son las anclas at: unidas a X por una proposicion en cualquier sentido (las mismas que muestra about). El estado de cada ancla sale de la resolucion existente (declared-anchors/states, tres valores resolved/changed/missing). 2) (certainty) devuelve {ref -> :firm|:moved|:loose} solo para nodos con al menos un apoyo; (certainty ref) el de uno, con sus apoyos y el estado de cada uno. Un nodo sin apoyos no aparece (no tiene certeza que medir). 3) (consequences) parte de cada nodo cuyo estado no es :firm y recorre las relaciones salientes y entrantes que no sean de ancla (grafo de graph-db, BFS sin repetir) y devuelve [{:from ref :state :reaches [refs]}]; (consequences ref) solo desde ese. 4) view-data agrega :certainty a cada nodo que la tenga y, en :looked, :certainty {:firm n :moved n :loose n :none n}. 5) Revisar: (reanchor! {:node ref :at "at:..." :reason s :to archivo}) declara con declare-add! una proposicion nueva que une el nodo al ancla nueva, con la misma relacion que tenia el ancla vieja (si hay varias, la primera por orden), firmada con ^{:by .. :at .. :reason s}; no toca la declaracion vieja (adentro no se borra). :reason es obligatorio y no vacio. 6) Bridge: GET /api/certainty?ref= (opcional), GET /api/consequences?ref= (opcional), POST /api/reanchor {node, at, reason, to?} con el autor del bridge. 7) Web: en el grafo el borde del nodo indica firme/movido/suelto (tokens success/warning/error); el resumen Mire agrega la cuenta; el inspector muestra el estado, sus apoyos y una seccion Consecuencias con RefLinks; en DocumentView un ancla cambiada o rota ofrece Anclar de nuevo: el usuario elige un bloque del documento actual como ancla nueva y escribe el motivo.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.support-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.support-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

support_test cubre: firme, movido y suelto con un nodo de dos apoyos; nodo sin apoyos ausente; consecuencias que llegan por dos saltos y no cruzan a una componente sin camino; reanchor! sin motivo falla y con motivo escribe una forma firmada con :reason y el nodo pasa a firme. view-data trae la cuenta. e2e: cambiar en disco el parrafo anclado deja el nodo movido/suelto en el grafo y re-anclarlo con motivo lo deja firme.

FILE:instruccion
Cold-bundle de la tarea task-sosten-minimo-certeza-y-consecuencia-de-un-cambio: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.support-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.support-test 'kimun.plugins.views-test 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

