FILE:desk/tasks/task-exportar-vista-a-spec-de-specir.md
---
sldb:
  by: agent
  at: '2026-11-28T00:50:35Z'
  authority: generated
  via: create_document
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

1) Leer los modelos de spec en /home/jp/proyectos/SLDB_1/sldb/src/sldb/models/notation/diagram_specs/{state,class_diagram,component,activity}.py y ejemplos en /home/jp/proyectos/SLDB_1/spec2viz/examples/ para las formas exactas de data. 2) Mapear: state -> data.states [{id,label}] y transitions [{from,to,on}] con on = rotulo de la relacion; class -> classes con relaciones; component -> nodes con contains desde :parent/nest; activity -> steps y flows. 3) Escribir YAML con clj-yaml. 4) Una notacion sin mapeo da error tipado export/unsupported. 5) Validar en el test con sldb notations validate si sldb esta en PATH (saltar con aviso si no).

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
Preflight solo-TaskDoc de la tarea task-exportar-vista-a-spec-de-specir: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

