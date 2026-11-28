FILE:desk/tasks/task-proyecciones-que-dicen-sus-reglas.md
---
sldb:
  by: agent
  at: '2026-11-28T08:58:29Z'
  authority: generated
  via: create_document
id: task-proyecciones-que-dicen-sus-reglas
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

# Proyecciones que dicen sus reglas

## Rationale

_Explain why this task exists or the business driver behind it._

Principios 2 y 8 adoptados en docs/v2/principios.md: toda proyeccion dice con que reglas se hace, que conserva y como se comprueba volviendo; toda respuesta dice hasta donde miro y distingue no hay de no se miro. Hoy render-view, export-spec y preview no lo dicen, y un documento sin marcado responde vacio sin decir por que.

## Goal

_Describe the concrete result this task must produce._

render-view, export-spec y preview devuelven una declaracion de proyeccion {:rules :conserves :check} y lo que se perdio medido; export-spec se comprueba volviendo (relee el YAML y compara nodos y relaciones con la vista); view-data dice en :looked que miro y por que una respuesta esta vacia; la web lo muestra.

## Scope

_State what is in scope and what is out of scope._

Dentro: resources/kimun/notations/*.edn (clave :projection), src/kimun/plugins/notation.cljc, src/kimun/plugins/spec_export.cljc y una lectura de spec en un namespace de surface (anillo que admite clj-yaml), src/kimun/surface/generate.cljc (preview), src/kimun/plugins/views.cljc, src/kimun/plugins/sexpr_sdk.cljc, bridge (cabeceras o envelope), prototypes/kimun-web/src/views/NotationView.jsx, GraphView.jsx, DocumentView.jsx y sus tests.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Cada notacion EDN agrega :projection {:rules "notation-contract §4-§6 con la notacion <id>" :conserves :part}; render-view devuelve :projection {:rules :conserves :check :lost {:skipped-links n :nodes-without-glyph 0}} con los skipped medidos. 2) export-spec: nueva operacion (export-check view notation) que exporta, relee el YAML (lector en kimun.surface.*, clj-yaml permitido), reconstruye pares (origen, relacion, destino) por los ids del spec y devuelve {:yaml :projection {:rules "specIR <tipo> desde la notacion <id>" :conserves :part :check :roundtrip :lost {:nodes [..] :edges [..]}}}; el bridge /api/view/export conserva text/yaml y agrega la cabecera X-Kimun-Lost con el conteo, y POST /api/view/check devuelve el JSON. 3) preview: cada archivo generado trae :projection {:rules "receta <nombre> en <archivo:linea>" :conserves :part :check :origin-per-block}. 4) view-data trae :looked {:mode :focus|:query|:hierarchy :depth :direction :limit :truncated :hidden-edges} y, para un foco doc:, :empty-reason "sin-marcado" o "archivo-inexistente" cuando no hay nodos. 5) Web: NotationView muestra 'Reglas: ... · conserva parte · se perdieron N links'; el boton YAML muestra lo perdido al volver; DocumentView distingue 'Este documento no tiene marcado' de 'El archivo no existe'; GraphView muestra el resumen de :looked.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.plugins.views-test 'kimun.surface.generate-test) (let [r (t/run-tests 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.plugins.views-test 'kimun.surface.generate-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Tests: render-view trae :projection con skipped medidos; export-check de un statechart pequeno da :lost vacio y uno con una relacion no representable la lista; view-data de doc: sin marcado da :empty-reason sin-marcado y de un archivo inexistente archivo-inexistente; preview trae :projection. vitest y e2e cubren los textos nuevos.

FILE:instruccion
Cold-bundle de la tarea task-proyecciones-que-dicen-sus-reglas: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.plugins.views-test 'kimun.surface.generate-test) (let [r (t/run-tests 'kimun.plugins.notation-test 'kimun.plugins.spec-export-test 'kimun.plugins.views-test 'kimun.surface.generate-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

