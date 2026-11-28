FILE:desk/tasks/task-editar-conserva-lo-ajeno.md
---
sldb:
  by: agent
  at: '2026-11-28T08:58:27Z'
  authority: generated
  via: create_document
id: task-editar-conserva-lo-ajeno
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

# Editar conserva lo ajeno

## Rationale

_Explain why this task exists or the business driver behind it._

Principio de edicion adoptado en docs/v2/principios.md: un cambio se aplica sobre la version que se vio, conserva lo que otro toco en otra parte y muestra el choque solo si tocaron lo mismo. Hoy un guardado con hash viejo se rechaza entero aunque el cambio ajeno este en otro parrafo.

## Goal

_Describe the concrete result this task must produce._

Con :expected-hash viejo y la version base que se vio, save-blocks!, write-file! y declare-add! fusionan en tres vias por lineas: si los cambios propios y ajenos no se solapan se escribe la fusion (conservando lo ajeno) y la respuesta lo dice; si se solapan falla con authoring/conflict y data con cada choque; la web muestra los choques.

## Scope

_State what is in scope and what is out of scope._

Dentro: un namespace nuevo de anillo 0 src/kimun/kernel/merge.cljc (diff3 por lineas, puro) y test/kimun/kernel/merge_test.cljc; src/kimun/plugins/authoring.cljc y sexpr_sdk.cljc; prototypes/kimun-web/bridge/server.py (pasa base); prototypes/kimun-web/src/views/AuthorWorkspace.jsx y RelationDialog.jsx; tests del bridge, vitest y e2e/authoring.spec.js.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) kimun.kernel.merge/merge3 [base ours theirs] por lineas: calcula los cambios de ours y de theirs respecto de base (LCS), los aplica si no se solapan (una insercion en el mismo punto de base cuenta como solape salvo que sea identica), devuelve {:merged texto} o {:conflicts [{:base-from :base-to :ours [lineas] :theirs [lineas]}]}. Sin dependencias, docstrings, anillo 0. 2) Las escrituras aceptan :base (el texto que se vio) junto con :expected-hash. Si el hash coincide se escribe como hoy. Si no coincide y hay :base: merge3(base, contenido-propio, disco); sin choques se escribe la fusion (pasando la comprobacion de la tarea task-cada-entrada-expone-una-operacion si esta integrada) y la respuesta trae :merged true; con choques se lanza authoring/conflict con data {:path :expected :actual :conflicts}. Sin :base, conflicto como hoy. 3) declare-add! es solo agregar al final: con hash viejo vuelve a leer el disco y agrega igual (conserva lo ajeno) salvo que el archivo ya no se lea; respuesta :merged true. 4) Bridge: body base (string) se pasa como :base. 5) Web: AuthorWorkspace manda base = contenido cargado; si la respuesta trae merged avisa 'Se conservaron cambios hechos fuera'; ante conflict muestra cada choque (lo tuyo y lo de fuera) y deja Recargar. RelationDialog ya no necesita Recargar por cambios ajenos en otras lineas.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.kernel.merge-test 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.kernel.merge-test 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

merge_test cubre: cambios en lineas distintas se fusionan, mismo tramo choca, insercion identica no choca, archivo vacio. Test SDK: guardar con hash viejo y base, con el disco cambiado en otro parrafo, escribe la fusion con los dos cambios; en el mismo parrafo falla con :conflicts. e2e: cambiar en disco un parrafo distinto y guardar conserva ambos; el mismo parrafo muestra el choque.

FILE:instruccion
Cold-bundle de la tarea task-editar-conserva-lo-ajeno: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.kernel.merge-test 'kimun.plugins.sexpr-sdk-test) (let [r (t/run-tests 'kimun.kernel.merge-test 'kimun.plugins.sexpr-sdk-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

