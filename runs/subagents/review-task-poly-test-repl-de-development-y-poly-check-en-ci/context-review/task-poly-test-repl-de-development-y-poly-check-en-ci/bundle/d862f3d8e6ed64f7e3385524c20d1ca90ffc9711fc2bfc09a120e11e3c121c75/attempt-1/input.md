FILE:desk/tasks/task-poly-test-repl-de-development-y-poly-check-en-ci.md
---
sldb:
  by: agent
  at: '2026-12-24T04:21:30Z'
  authority: generated
  via: save_document_payload
id: task-poly-test-repl-de-development-y-poly-check-en-ci
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias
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

# Poly test, REPL de development y poly check en CI

## Rationale

_Explain why this task exists or the business driver behind it._

JP decidió el 2026-12-23 mover kimun a la JVM, como servicio si hace falta, y usar Polylith como lo define su guía; volver a Babashka se verá cuando esto esté probado y estable. Hoy poly no corre en CI, no hay tag stable-* y los projects no incluyen los tests, así que no hay pruebas incrementales.

## Goal

_Describe the concrete result this task must produce._

CI corre poly check y la suite en la JVM, marca un punto estable al pasar, y en local poly test corre solo lo afectado por un cambio.

## Scope

_State what is in scope and what is out of scope._

Dentro: .github/workflows/ci.yml, workspace.edn, projects/*/deps.edn, development/, docs/v2/19-polylith.md, docs/operacion-agentes.md. Fuera: borrar capas y anillos.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama feat/poly-test, sobre main. (1) kimun.test-util pasa a ser el componente test-util (interface kimun.test-util.interface); lo usan solo los tests: entra en :dev y en el alias :test de los projects. (2) Los tests de todo el repo (test/kimun/*_test.cljc) pasan a projects/kimun/test; test/fixtures no se mueve. (3) workspace.edn usa el corredor externo polylith-external-test-runner, porque kimun abre procesos hijos con su propio classpath; los tests corren solo desde el project kimun, que lleva todos los bricks. Se invoca con clojure -M:poly test. (4) development/src trae un namespace para abrir el REPL con todo el código (clojure -M:dev:test). (5) CI: un job nuevo corre poly check y scripts/test_jvm.sh; si todo CI pasa en main, mueve el tag stable-main. La suite completa sigue en CI; poly test es para correr lo afectado en local. (6) docs/v2/19-polylith.md y docs/operacion-agentes.md dicen cómo usarlo.

## Validation

_List the checks required before this task can close._

- poly check
- poly test
- bb lint
- CI en verde en main

## Done When

_Name the observable condition that makes the task complete._

CI pasa con poly check y la suite en la JVM, existe un tag stable-* puesto por CI y un cambio en un brick corre solo sus tests y los de quienes dependen de él.

FILE:instruccion
Cold-bundle de la tarea task-poly-test-repl-de-development-y-poly-check-en-ci: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
