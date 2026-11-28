FILE:desk/tasks/task-control-de-conflictos-al-guardar.md
---
sldb:
  by: agent
  at: '2026-11-28T01:21:47Z'
  authority: generated
  via: save_document_payload
id: task-control-de-conflictos-al-guardar
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- b4bed004
- test/kimun/plugins/sexpr_sdk_test.cljc
- prototypes/kimun-web/bridge/tests/test_bridge.py
- prototypes/kimun-web/e2e/authoring.spec.js
- runs/subagents/2026-11-28-task-control-de-conflictos-al-guardar/REPORT.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Control de conflictos al guardar

## Rationale

_Explain why this task exists or the business driver behind it._

POST /api/author/save sobrescribe el archivo sin comparar: si git, otra sesion o un agente lo cambio entre leer y guardar, ese cambio se pierde. docs/v2/drafts/diseno-vistas-y-grafo.md §3.6 adopta la regla expected de SLDB Surface y graph_ui.

## Goal

_Describe the concrete result this task must produce._

Toda escritura de autoria (save-blocks!, write-file!, declare-add!) acepta el hash sha-256 del contenido leido; si el archivo en disco ya no tiene ese hash falla con el error tipado authoring/conflict sin escribir; el bridge lo responde como HTTP 409 y la vista Autoria muestra el conflicto con un boton Recargar sin perder el texto editado.

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/plugins/authoring.cljc, src/kimun/plugins/sexpr_sdk.cljc (funciones y entradas de sdk-catalog), test/kimun/plugins/sexpr_sdk_test.cljc o un test nuevo test/kimun/plugins/authoring_test.cljc, prototypes/kimun-web/bridge/server.py, prototypes/kimun-web/bridge/tests/test_bridge.py, prototypes/kimun-web/src/services/kimunClient.js, prototypes/kimun-web/src/views/AuthorWorkspace.jsx, prototypes/kimun-web/e2e/authoring.spec.js. Fuera: cambiar el formato de bloques o las rutas existentes.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) authoring/decompose-document agrega :content-hash = kimun.host.hash/sha256-hex de los bytes UTF-8 del archivo en disco. 2) save-document!, write-file! y declare-add! aceptan un mapa de opciones con :expected-hash; si viene y difiere del hash actual lanzan (kimun.kernel.err) con tipo :authoring/conflict y data {:path :expected :actual} sin escribir; sin :expected-hash el comportamiento no cambia. 3) SDK: aridades (save-blocks! path blocks opts), (write-file! path content opts), (declare-add! to form opts) y sdk-catalog actualizado. 4) Bridge: el body acepta expected_hash y lo pasa a la expresion; el tipo authoring/conflict se responde con 409 y el envelope de error. 5) Cliente y AuthorWorkspace: guardar envia el contentHash del documento cargado; ante 409 la vista muestra 'El archivo cambio en disco desde que lo abriste' con Recargar, y el texto editado sigue visible. DECISIONES (preflight-1): El hash es sha256 hex de los bytes exactos del archivo en disco, sin normalizar; decompose-doc lo devuelve como :content-hash y el cliente devuelve ese mismo valor. Las opciones son un tercer argumento opcional: las aridades viejas siguen funcionando. Campo JSON expected_hash (string, opcional; si se omite no se compara). La respuesta 409 usa el envelope de error existente: {ok:false, error:{type:'authoring/conflict', message, data:{path, expected, actual}}}. Recargar pide confirmacion, relee el disco y reemplaza el borrador; hasta entonces el borrador queda visible. Los tests de Clojure van en test/kimun/plugins/sexpr_sdk_test.cljc.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Un test de Clojure muestra que guardar con hash viejo falla sin tocar el archivo y con hash vigente escribe; un test del bridge recibe 409; una e2e modifica el archivo en disco entre cargar y guardar y ve el aviso de conflicto.

FILE:instruccion
Cold-bundle de la tarea task-control-de-conflictos-al-guardar: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

