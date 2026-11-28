FILE:desk/tasks/task-cada-entrada-expone-una-operacion.md
---
sldb:
  by: agent
  at: '2026-11-28T08:58:23Z'
  authority: generated
  via: create_document
id: task-cada-entrada-expone-una-operacion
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

# Cada entrada expone una operacion

## Rationale

_Explain why this task exists or the business driver behind it._

Principio de edicion adoptado en docs/v2/principios.md: todo lo que se puede hacer es una operacion de kimun y cada entrada (CLI, MCP, HTTP, web) solo la expone; un cambio se propone, se comprueba y solo si pasa se escribe. Hoy el bridge de kimun-web arma expresiones compuestas ((do (write-file! ...) (decompose-doc ...))), /api/file lee el disco directo, y save-blocks!/write-file! escriben archivos kimun/*.clj sin comprobar que las declaraciones sigan leyendose.

## Goal

_Describe the concrete result this task must produce._

Cada ruta de prototypes/kimun-web/bridge/server.py llama exactamente a una operacion del SDK (un nombre de sdk-catalog) con sus argumentos, sin (do ...) ni lecturas de disco propias; las escrituras sobre kimun/**/*.clj comprueban antes de escribir que el proyecto se sigue leyendo con el contenido nuevo y, si no, fallan con el error declare/* sin escribir.

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/bridge/server.py y bridge/tests/test_bridge.py; src/kimun/plugins/sexpr_sdk.cljc (operaciones que falten y su catalogo); src/kimun/plugins/authoring.cljc (comprobacion antes de escribir); test/kimun/plugins/sexpr_sdk_test.cljc; src/kimun/surface/http/routes.cljc si arma expresiones compuestas. Fuera: cambiar la web salvo lo que rompa por el cambio de forma de respuesta.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Inventariar las rutas del bridge y la expresion o lectura que usa cada una. 2) Donde haya composicion o lectura directa, crear o usar una operacion del SDK: /api/file -> (read-file p); /api/author/save -> save-blocks! o write-file! devuelven ellos mismos el documento descompuesto despues de escribir (cambiar su valor de retorno a {:written .. :document (decompose-doc ..)} o equivalente documentado), sin (do ...). 3) Comprobacion: si la ruta de destino esta bajo kimun/ y termina en .clj, leer el proyecto con declare/read-project sobre el conjunto de archivos con el contenido nuevo en memoria; si falla, propagar el error declare/* y no escribir. Igual para write-file!. declare-add! ya valida: no duplicar. 4) Test del bridge que registra cada expresion que manda al REPL y al MCP (cliente falso o espia) y comprueba que cada una es una llamada (op args...) con op en el catalogo de sdk-catalog, para todas las rutas. 5) Test Clojure: save-blocks! que dejaria kimun/x.clj ilegible falla con declare/* y el archivo queda igual.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

El test espia del bridge cubre todas las rutas GET y POST y pasa; el test Clojure de escritura rechazada pasa y falla sin el cambio; no queda (do  ni open( de archivos del proyecto en server.py.

FILE:instruccion
Cold-bundle de la tarea task-cada-entrada-expone-una-operacion: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

