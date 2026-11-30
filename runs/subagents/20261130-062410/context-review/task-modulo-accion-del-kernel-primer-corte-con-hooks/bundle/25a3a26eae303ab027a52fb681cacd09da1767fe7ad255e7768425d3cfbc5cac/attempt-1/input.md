FILE:desk/tasks/task-modulo-accion-del-kernel-primer-corte-con-hooks.md
---
sldb:
  by: agent
  at: '2026-11-30T05:06:12Z'
  authority: generated
  via: create_document
id: task-modulo-accion-del-kernel-primer-corte-con-hooks
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co.md
---

# Modulo Accion del kernel, primer corte con hooks

## Rationale

_Explain why this task exists or the business driver behind it._

JP, 2026-11-30: falta Accion en el kernel, con hooks y un lugar para meter codigo ejecutable (drawer task-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co). La definicion es ~/proyectos/SLDB_1/sldb/docs/spec/abiertos/hooks.md, seccion Definicion: un hook es un nodo con autor que lleva algo ejecutable, con disparo, condicion y efecto; el modulo evalua la condicion con Consulta, corre lo ejecutable por Puertos y registra el resultado como hecho con origen.

## Goal

_Describe the concrete result this task must produce._

Existe kimun.kernel.action con hooks declarados en kimun/*.clj (def-hook), disparo a mano y antes de escribir, efectos calcular y rechazar, las cuatro compuertas y el registro del resultado como proposicion calculada; se expone como operacion del SDK y por las entradas que ya exponen ops.

## Scope

_State what is in scope and what is out of scope._

Dentro: (1) forma def-hook en el vocabulario de declaraciones (lib.session/lib.declare, junto a def-plugin): (def-hook nombre "doc" {:on #{:manual :before-write} :when <consulta Datalog en vector, opcional> :effect :calculate|:reject :scope :calculate|:write-inside :run (fn [ctx] ...)}). Lo ejecutable es la fn Clojure evaluada en el mismo sci aislado de las declaraciones. El hook queda en kernel.graph.db como los plugins (nueva op :def-hook, con su autor :by de la metadata como toda declaracion) y en Datalevin con atributos :hook/name y :hook/spec-edn agregados a kimun-schema. (2) kimun.kernel.action.hooks: (select db evento) los hooks cuyo :on contiene el tipo de evento; (run! db hook evento {:execute f}) evalua :when con kimun.kernel.query.datalog (si da vacio no corre: resultado :skipped con reason), llama a f (el puerto que ejecuta, recibido por argumento, nunca sci directo en el kernel), y devuelve el resultado: para :calculate, proposiciones nuevas con :how :calculated y :by "hook <nombre>"; para :reject, {:rejected true :reason ...}. Compuertas: la condicion; el autor (el resultado lleva el :by del hook en su origen: (prov) "por el hook X declarado por Y"); el alcance (un hook :calculate que devuelve un rechazo o escribe es un error action/out-of-scope); el origen (lo producido nunca es :declared). (3) Puerto kimun.kernel.ports.exec: protocolo Executor con una implementacion en ops que evalua la fn del hook en sci (lib.session). (4) Enganche antes-de-escribir: ops.sdk save-document! (y toda escritura que ya pase por kimun.kernel.projection.write/save!) compone en :before-write los hooks :before-write; si alguno rechaza, la escritura no ocurre y la respuesta es el error action/rejected con el nombre del hook y su reason, sin tocar el archivo. (5) Operaciones del SDK: (hooks) lista los hooks con disparo, efecto, alcance y autor; (run-hook nombre sujeto) dispara a mano y devuelve el resultado; lo calculado se agrega a la sesion como proposiciones :calculated (no se escribe a kimun/*.clj). (6) check_rings: modulo kimun.kernel.action. que puede requerir base, ports, graph, query y support (el spec dice Consulta y Sosten); nadie del kernel lo requiere salvo ese orden. (7) Docs: docs/v2/principios.md (Accion existe en su primer corte; criterio 4), docs/v2/03-estandares-de-codigo.md §1, AGENTS.md si corresponde. Fuera: disparo por cambio de ancla o de estado; efectos observar y proponer; comandos externos (ports.exec con shell); bridge y web (no se agrega endpoint nuevo en esta tarea).

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree /home/jp/proyectos/kimun-kernel2 y rama feat/kernel-fuera, despues de integrada task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel y rebasada sobre main. DECISIONES: (a) un hook nunca corre por una consulta: solo por (run-hook) o por una escritura. (b) Sin hooks declarados, toda escritura se comporta exactamente como hoy (las pruebas existentes de save-document! no cambian). (c) La fn :run recibe un mapa ctx con :event, :subject, :db-summary (lo que ya expone summary) y :text (en :before-write, el texto final), y devuelve un mapa: {:propositions [[r a b] ...]} para :calculate o {:reject "motivo"} para :reject; otra forma es error action/bad-result. (d) Pruebas: un namespace test/kimun/kernel/action/hooks_test.cljc y casos en sexpr_sdk_test para el enganche de escritura y (run-hook). (e) Comandos: todo bb y bin/kimun como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb ...; playwright sin flock. (f) Evidencia en runs/subagents/2026-11-30-task-modulo-accion-primer-corte/; REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

def-hook se declara y se lista; un hook :reject declarado bloquea una escritura con el error action/rejected y el archivo queda igual; un hook :calculate disparado a mano agrega proposiciones :calculated con el origen del hook; un hook sin cumplir :when no corre; bb lint aplica la regla del modulo action; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-modulo-accion-primer-corte/.

FILE:instruccion
Cold-bundle de la tarea task-modulo-accion-del-kernel-primer-corte-con-hooks: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

