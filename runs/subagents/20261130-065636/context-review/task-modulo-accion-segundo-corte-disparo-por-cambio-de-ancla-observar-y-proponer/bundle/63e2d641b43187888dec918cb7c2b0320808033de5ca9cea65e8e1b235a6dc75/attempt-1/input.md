FILE:desk/tasks/task-modulo-accion-segundo-corte-disparo-por-cambio-de-ancla-observar-y-proponer.md
---
sldb:
  by: agent
  at: '2026-11-30T06:56:06Z'
  authority: generated
  via: create_document
id: task-modulo-accion-segundo-corte-disparo-por-cambio-de-ancla-observar-y-proponer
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

# Modulo Accion, segundo corte - disparo por cambio de ancla, observar y proponer

## Rationale

_Explain why this task exists or the business driver behind it._

El primer corte de Accion (d43265a4) dejo fuera, a proposito, el disparo por cambio en algo anclado y los efectos observar y proponer que define ~/proyectos/SLDB_1/sldb/docs/spec/abiertos/hooks.md (Definicion). Proponer es lo que necesitan el diseno del modelo semantico (docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.5 y §5.9: domainIncludes y Jev producen :proposed) y la persona en el medio del spec: un efecto con consecuencia no se ejecuta, deja una propuesta. JP pidio seguir implementando lo que no depende de sus decisiones.

## Goal

_Describe the concrete result this task must produce._

Un hook puede dispararse cuando Sosten detecta que algo anclado cambio, puede observar (correr algo y anclar su resultado con huella, :how :observed) y proponer (dejar proposiciones :proposed que una persona declara o descarta), y su condicion :when recibe el sujeto como entrada.

## Scope

_State what is in scope and what is out of scope._

Dentro: (1) disparo :anchor-changed: kimun.kernel.action.hooks/on-support recibe el resultado de certeza de kimun.kernel.support.support (nodos con estado moved o loose) y corre los hooks con :on :anchor-changed una vez por nodo afectado, con el nodo como sujeto; ops.sdk lo llama desde la op que ya calcula certeza solo cuando se pide explicitamente con (certainty {:run-hooks true}) o desde la op nueva (react) que calcula certeza y dispara; nunca desde una consulta comun (principio 8: preguntar no cambia el grafo; hooks.md: un hook no corre por una consulta). (2) efecto :observe: la fn devuelve {:observed [{:r r :a a :value v}]}; cada valor se registra como proposicion :how :observed con :by del hook y, cuando el valor viene de un archivo, con ancla (at ...) y la huella del contenido; alcance requerido :calculate (observar no escribe afuera). (3) efecto :propose: la fn devuelve {:propositions [[r a b] ...] :why "texto"}; quedan como :how :proposed (el valor reservado de kernel.graph.db, que hasta hoy nadie producia) con :by del hook y el motivo; ops nuevas (proposals), (accept-proposal id) y (dismiss-proposal id reason): aceptar escribe la proposicion como declarada en kimun/*.clj por el camino existente de declare-add! con :by de quien acepta y :reason; descartar deja el hecho del descarte como proposicion calculada sobre la propuesta (principio 7: no se borra). (4) :when con el sujeto: la consulta Datalog recibe ?subject como input (:in $ ?subject) cuando el hook la declara con ese input. (5) check_rings sin cambios de reglas salvo lo que el codigo pida dentro de lo permitido. (6) Docs: docs/v2/principios.md (criterio 4 y la decision sobre Accion), docs/v2/03-estandares-de-codigo.md §1 si cambia algo. Fuera: disparo por cambio de estado de un nodo; comandos externos; Jev; la web (ningun endpoint nuevo).

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-accion2, rama feat/accion-2, desde main. DECISIONES: (a) las propuestas viven en la sesion viva como las calculadas del primer corte y se pierden al recargar, salvo que se acepten; persistir propuestas pendientes queda para otra tarea. (b) Un hook :observe o :propose con :scope :write-inside es error action/out-of-scope: en este corte ninguno escribe afuera. (c) Aceptar una propuesta pasa por el guardia antes-de-escribir del primer corte. (d) Sin hooks :anchor-changed, (certainty) responde exactamente igual que hoy, byte a byte. (e) Pruebas en test/kimun/kernel/action/hooks_test.cljc y test/kimun/ops/sdk_test.cljc. (f) Comandos: todo bb y bin/kimun como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter $HOME/bin/memcap 3 bb ...; playwright sin flock. (g) Evidencia en runs/subagents/2026-11-30-task-modulo-accion-segundo-corte/; REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

Un hook :anchor-changed corre al pedir (react) sobre un nodo movido y no corre en (certainty) comun; un hook :observe registra proposiciones :observed con ancla y huella; un hook :propose deja :proposed que (proposals) lista, (accept-proposal) declara en kimun/*.clj con autor y motivo, y (dismiss-proposal) descarta sin borrar; :when recibe ?subject; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-modulo-accion-segundo-corte/.

FILE:instruccion
Cold-bundle de la tarea task-modulo-accion-segundo-corte-disparo-por-cambio-de-ancla-observar-y-proponer: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

