FILE:desk/tasks/task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige.md
---
sldb:
  by: agent
  at: '2026-12-24T15:14:39Z'
  authority: generated
  via: create_document
id: task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-partir-rdf-por-lo-que-cada-parte-es
- task-partir-models-por-lo-que-cada-parte-es
- task-partir-pkg-por-lo-que-cada-parte-es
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

# Dar vuelta sdk: cada brick aporta sus funciones y la base elige

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks hasta que el repo sea un Polylith ordenado. sdk conoce todas las funciones de kimun, así que quien lo usa arrastra casi todos los bricks y poly test corre casi todo ante cualquier cambio.

## Goal

_Describe the concrete result this task must produce._

sdk no depende de ningún brick del dominio: define qué es un grupo de funciones y los junta; cada grupo vive con su dueño.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/sdk, project-session, los componentes que reciben un grupo, bases y projects. Fuera: cambiar qué hace una función del SDK, su nombre, su firma o su texto de ayuda.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/sdk-por-grupos sobre main con rdf, models y pkg ya partidos. Un grupo es un mapa {:name, :catalog, :fns}: :catalog son sus entradas de ayuda y :fns una función que recibe el contexto de la sesión y devuelve {nombre función}. sdk junta los grupos que le pasan, rechaza nombres repetidos y arma sdk-catalog solo con los incluidos. project-session/open recibe los grupos por argumento y no requiere sdk ni los grupos. Cada base nombra los grupos que ofrece: cli y mcp todos; http, los que usan sus rutas. Cada grupo vive en el componente dueño de la operación, en kimun.<brick>.interface.sdk; si eso forma un ciclo, va al participante de más arriba y se anota en el commit. Los projects quedan solo con los bricks que alcanzan sus bases.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

sdk no requiere ningún componente del dominio; project-session no requiere sdk; un test compara el catálogo completo de cli con el de antes (mismos nombres, firmas y ayuda); se anota cuántos bricks lleva cada project antes y después.

FILE:instruccion
Cold-bundle de la tarea task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
