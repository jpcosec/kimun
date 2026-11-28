FILE:desk/tasks/task-referencias-comunes-entre-vistas.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:07Z'
  authority: generated
  via: save_document_payload
id: task-referencias-comunes-entre-vistas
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

# Referencias comunes entre vistas

## Rationale

_Explain why this task exists or the business driver behind it._

El dueno pidio navegabilidad y 'un lenguaje semantico comun' entre vistas separadas (docs/v2/drafts/diseno-vistas-y-grafo.md §1 y §3.1). Hoy los IDs de nodo los arma kimun.plugins.graph-db/node-id ad hoc y no se pueden parsear ni resolver.

## Goal

_Describe the concrete result this task must produce._

Un namespace de anillo 0 kimun.kernel.ref que parsea y renderiza referencias canonicas (term, at:, doc:, files:, generated:, prop:, rel:, view:) segun la tabla de §3.1; graph-db/node-id lo usa; el SDK expone (ref s) y (resolve-ref s) contra la sesion viva; el bridge expone GET /api/resolve?ref=.

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/kernel/ref.cljc (nuevo, anillo 0, sin I/O, docstrings), src/kimun/plugins/graph_db.cljc, src/kimun/plugins/sexpr_sdk.cljc, test/kimun/kernel/ref_test.cljc (nuevo), test/kimun/plugins/graph_db_test.cljc, prototypes/kimun-web/bridge/server.py y su test, prototypes/kimun-web/src/services/kimunClient.js (funcion resolveRef). Fuera: cambiar la UI.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) kimun.kernel.ref: (parse s) -> {:kind :term|:anchor|:doc|:files|:generated|:proposition|:relation|:view, ...campos} y (render m) inverso; ida y vuelta estable (test.check o tabla); un string sin prefijo es termino; at: usa 'at:<ruta>#<edn del vector localizador>' igual que hoy graph-db. (label m) da un rotulo corto. 2) graph-db/node-id delega en ref/render sin cambiar los IDs actuales (los tests de graph_db siguen verdes). 3) SDK resolve-ref: devuelve {:ref :kind :label :origin (:source para anclajes y docs, :own para terminos, proposiciones, relaciones y vistas declaradas en kimun/, :generated para generated) :status (para anclajes: :resolved|:changed|:missing desde (anchors {:path ..})) :types (type-bindings del nodo) :views [vistas donde se puede abrir: "graph" siempre; "document" para doc/anclaje/generated; "ide" para doc y anclaje]} y error tipado ref/unknown si no existe. Entradas en sdk-catalog. 4) Bridge GET /api/resolve?ref= via REPL; cliente resolveRef(ref). 5) Agregar el namespace al anillo 0 de scripts/check_rings.clj si hace falta y a kimun/architecture.clj si la lista es explicita. DECISIONES (preflight-1): (ref s) con string devuelve el mapa parseado y (ref m) con mapa devuelve el string. /api/resolve responde con el envelope de los demas endpoints ({ok, data:{value}}), y ref/unknown se responde 404 con el envelope de error. :status solo existe para anclajes; las demas clases lo omiten. Que existe significa: un termino aparece en alguna proposicion, tipo o binding; at: o doc: es un archivo que existe (el anclaje puede estar cambiado o roto, eso va en :status); files: encuentra al menos un archivo; generated: aparece en (preview); prop: es un id de la BD; rel: es una relacion declarada; view: se acepta siempre como :unknown-kind hasta que exista def-view (otra tarea) y no falla.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.kernel.ref-test) (let [r (t/run-tests 'kimun.kernel.ref-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.graph-db-test) (let [r (t/run-tests 'kimun.plugins.graph-db-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

## Done When

_Name the observable condition that makes the task complete._

ref_test cubre parse/render de las ocho clases y la ida y vuelta; graph_db_test sigue verde; resolve-ref sobre el repo devuelve clase, origen y estado para un termino, un anclaje de src/kimun/kernel/db.cljc y un doc; el bridge responde /api/resolve.

FILE:instruccion
Cold-bundle de la tarea task-referencias-comunes-entre-vistas: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.kernel.ref-test) (let [r (t/run-tests 'kimun.kernel.ref-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.graph-db-test) (let [r (t/run-tests 'kimun.plugins.graph-db-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

