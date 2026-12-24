FILE:desk/tasks/task-borrar-los-bricks-y-funciones-que-nadie-usa-y-juntar-lo-repetido.md
---
sldb:
  by: agent
  at: '2026-12-24T15:50:35Z'
  authority: generated
  via: create_document
id: task-borrar-los-bricks-y-funciones-que-nadie-usa-y-juntar-lo-repetido
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/auditoria-bricks-2026-12-24.md
depends_on:
- task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Borrar los bricks y funciones que nadie usa y juntar lo repetido

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): repo como Polylith ordenado, protegido por poly. Auditoría de cortes: docs/v2/drafts/auditoria-bricks-2026-12-24.md

## Goal

_Describe the concrete result this task must produce._

Todo brick y toda función de interface tiene quien la use, y cada cosa se hace en un solo lugar.

## Scope

_State what is in scope and what is out of scope._

Dentro: puntos 1, 4, 5, 7 y 8 de la auditoría. Fuera: workspace-io.provider y el protocolo WorkspaceIO (se quedan); session, query, graph y datalevin; cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/sin-codigo-muerto sobre main con sdk por grupos. Se borran parse-contract, triple-class, analysis.query y workspace-io.clj-edit con sus tests, y se corrige el párrafo de docs/v2/04 que nombra parse-contract. git pasa a ser el único componente que ejecuta git. Los constructores de respuesta quedan solo en envelope, y out solo escribe la salida. sha256 y utf8-bytes quedan solo en host. Se quitan de cada interface las funciones de la lista 7, salvo las de protocolos de contract. Antes de borrar cada cosa se comprueba con git grep, también en kimun/packages, python, scripts y tests.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

poly check no da avisos 207; ningún componente fuera de git lanza git; ninguna de las funciones de la lista 7 sigue en una interface.

FILE:instruccion
Cold-bundle de la tarea task-borrar-los-bricks-y-funciones-que-nadie-usa-y-juntar-lo-repetido: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
