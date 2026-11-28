FILE:desk/tasks/task-cierre-de-pendientes-de-vistas-y-proyecciones.md
---
sldb:
  by: agent
  at: '2026-11-28T22:04:08Z'
  authority: generated
  via: create_document
id: task-cierre-de-pendientes-de-vistas-y-proyecciones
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

# Cierre de pendientes de vistas y proyecciones

## Rationale

_Explain why this task exists or the business driver behind it._

Pendientes declarados en los reportes de las tareas integradas el 2026-11-28 (runs/subagents/2026-11-28-task-proyecciones-que-dicen-sus-reglas/REPORT.md, ...-task-autor-y-origen-de-cada-proposicion/REPORT.md, ...-task-web-navegador-de-documentos/REPORT.md): la CLI exporta sin comprobar la vuelta, la vista de notacion no dice que miro, la referencia canonica de un extremo esta duplicada en dos anillos, Datalog no ve el autor y el origen, y el hover del documento no tiene e2e.

## Goal

_Describe the concrete result this task must produce._

kimun view export comprueba la vuelta y la informa; render-view trae :looked y NotationView muestra el resumen Mire; graph-db usa la misma funcion de referencia canonica que declared-anchors (una sola implementacion); datalog/db->datoms proyecta :how y :by de las proposiciones; una e2e cubre el autor en el hover del documento.

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/plugins/core_plugins.cljc (view export), src/kimun/plugins/notation.cljc, src/kimun/plugins/graph_db.cljc, src/kimun/surface/declared_anchors.cljc, src/kimun/kernel/datalog.cljc, sus tests; prototypes/kimun-web/src/views/NotationView.jsx y e2e/document.spec.js. Fuera: cambiar formatos de salida existentes salvo agregar claves.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) CLI view export: usar export-check; con --out escribe el YAML y el envelope trae :projection (incluye :lost); sin --out devuelve :yaml y :projection. Test CLI. 2) render-view: agregar :looked de view-data a su salida; NotationView usa el formateador existente de Mire (src/projections/projectionText.js). 3) Una sola referencia canonica: graph-db/node->ref delega en kimun.surface.declared-anchors/endpoint-ref (plugins puede requerir surface); borrar la duplicacion y conservar el test que fija que dan lo mismo, ahora trivial, reemplazandolo por los tests de ids existentes de graph_db_test que deben seguir verdes sin cambios. 4) datalog: db->datoms agrega atributos :proposition/how y :proposition/by (en kimun-schema) para cada proposicion; test con una query Datalog que filtra por :proposition/how :observed. 5) e2e/document.spec.js: al pasar el cursor sobre el tramo anclado aparece 'declarada (sin autor)' o el autor del fixture.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.graph-db-test 'kimun.kernel.datalog-test 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.cli.main-test) (let [r (t/run-tests 'kimun.plugins.graph-db-test 'kimun.kernel.datalog-test 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.cli.main-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Tests CLI, notation, graph_db, datalog y la e2e nueva pasan y fallan sin el cambio; no queda una segunda implementacion de la referencia canonica (grep de node->ref muestra delegacion).

FILE:instruccion
Cold-bundle de la tarea task-cierre-de-pendientes-de-vistas-y-proyecciones: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.graph-db-test 'kimun.kernel.datalog-test 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.cli.main-test) (let [r (t/run-tests 'kimun.plugins.graph-db-test 'kimun.kernel.datalog-test 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.cli.main-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

