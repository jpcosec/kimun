FILE:desk/tasks/task-exportar-vista-a-spec-de-specir.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:11Z'
  authority: generated
  via: save_document_payload
id: task-exportar-vista-a-spec-de-specir
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-notaciones-de-specir-en-kimun
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Exportar vista a spec de specIR

## Rationale

_Explain why this task exists or the business driver behind it._

specIR y sldb ya renderizan PlantUML, Mermaid, BPMN y D2 desde un spec YAML. kimun no debe reimplementar esos renderers: basta con escribir el spec (docs/v2/drafts/diseno-vistas-y-grafo.md §3.4; adaptador periferico permitido por el dueno el 2026-11-16).

## Goal

_Describe the concrete result this task must produce._

(view->spec spec-o-vista notacion) produce el spec YAML de specIR (id, title, type, version, data) para los tipos state, class, component y activity a partir de la vista resuelta, y el comando kimun view export --view <nombre-o-spec-edn> --notation <n> --out <archivo.yml> lo escribe; el YAML pasa sldb notations validate.

## Scope

_State what is in scope and what is out of scope._

Dentro: un namespace kimun.plugins.spec-export, el comando CLI en el grupo de plugins de src/kimun/plugins/core_plugins.cljc (o donde viven los comandos declarativos), src/kimun/plugins/sexpr_sdk.cljc, test/kimun/plugins/spec_export_test.cljc, prototypes/kimun-web/bridge/server.py (GET /api/view/export devuelve el YAML como texto) y su test. Fuera: llamar a specir desde kimun (no se envuelve otro CLI).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Leer los modelos de spec en /home/jp/proyectos/SLDB_1/sldb/src/sldb/models/notation/diagram_specs/{state,class_diagram,component,activity}.py y ejemplos en /home/jp/proyectos/SLDB_1/spec2viz/examples/ para las formas exactas de data. 2) Mapear: state -> data.states [{id,label}] y transitions [{from,to,on}] con on = rotulo de la relacion; class -> classes con relaciones; component -> nodes con contains desde :parent/nest; activity -> steps y flows. 3) Escribir YAML con clj-yaml. 4) Una notacion sin mapeo da error tipado export/unsupported. 5) Validar en el test con sldb notations validate si sldb esta en PATH (saltar con aviso si no). DECISIONES (preflight-1): Namespace kimun.plugins.spec-export en src/kimun/plugins/spec_export.cljc, por la convencion de Clojure. La entrada es la misma de render-view (un spec o el nombre de una vista) mas un id de notacion; internamente se resuelve con render-view y se mapea su salida §11. Tipos: statechart -> state, uml-class -> class, component -> component, activity -> activity. id = nombre de la vista o 'kimun-view', saneado a [a-z0-9-]; title = doc de la vista o label del foco; version = 1. El id de cada nodo es su ref saneado (cada no alfanumerico se vuelve _) y label es su label. state: transitions[{from, to, on: nombre de relacion}]. Las claves exactas requeridas salen de los modelos de sldb diagram_specs: el ejecutor los lee y los cumple. El error es tipado export/unsupported con data {:notation}. El SDK agrega (export-spec spec-o-vista notacion) que devuelve el YAML como string, con su entrada en sdk-catalog. El endpoint es GET /api/view/export?view=<nombre>&notation=<id>, o POST con {spec, notation}, y responde text/yaml. El CLI escribe --out confinado a la raiz del proyecto. sldb esta en PATH en esta maquina (/home/jp/anaconda3/bin/sldb): el test lo ejecuta de verdad, y omitirlo solo vale donde sldb no existe.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.spec-export-test) (let [r (t/run-tests 'kimun.plugins.spec-export-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- sldb notations validate --help

## Done When

_Name the observable condition that makes the task complete._

spec_export_test exporta un grafo de estados y uno de componentes y ambos YAML pasan sldb notations validate; el comando escribe el archivo; el bridge sirve el YAML.

FILE:instruccion
Cold-bundle de la tarea task-exportar-vista-a-spec-de-specir: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.spec-export-test) (let [r (t/run-tests 'kimun.plugins.spec-export-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- sldb notations validate --help

