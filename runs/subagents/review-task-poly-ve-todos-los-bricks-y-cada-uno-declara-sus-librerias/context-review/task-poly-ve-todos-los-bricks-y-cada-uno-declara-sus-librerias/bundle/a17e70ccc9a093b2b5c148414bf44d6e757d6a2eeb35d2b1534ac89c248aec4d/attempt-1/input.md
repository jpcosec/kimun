FILE:desk/tasks/task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias.md
---
sldb:
  by: agent
  at: '2026-12-24T04:12:41Z'
  authority: generated
  via: save_document_payload
id: task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-kimun-corre-en-la-jvm-con-su-suite-en-verde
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

# Poly ve todos los bricks y cada uno declara sus librerías

## Rationale

_Explain why this task exists or the business driver behind it._

JP decidió el 2026-12-23 mover kimun a la JVM, como servicio si hace falta, y usar Polylith como lo define su guía; volver a Babashka se verá cuando esto esté probado y estable. poly 0.3.33 ve 30 de 36 componentes porque seis no tienen deps.edn, y los demás tienen :deps vacío aunque usen librerías que Babashka trae incluidas.

## Goal

_Describe the concrete result this task must produce._

poly check ve los 36 componentes y las 3 bases, sin errores, y cada deps.edn declara las librerías que su src y su test usan.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/*/deps.edn, bases/*/deps.edn, deps.edn, projects/*/deps.edn, versions.edn y scripts/versions.clj (versiones declaradas una sola vez). Fuera: mover código entre bricks.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama feat/poly-bricks, sobre main. (1) Cada components/*/deps.edn y bases/*/deps.edn declara en :deps las librerías que requiere su src y en el alias :test las que solo requiere su test; se crean los seis que faltan (capabilities, detector, doctor, runtime, specir-core, workspace-io). (2) projects/*/deps.edn y el alias :dev del deps.edn raíz incluyen los bricks con :local/root, como el repo de poly, así las librerías llegan solas. (3) Las versiones se declaran solo en versions.edn (:maven, con polylith/clj-poly); scripts/versions.clj escribe y revisa todos los deps.edn y falla si un brick usa una coordenada no declarada. La suite en la JVM es scripts/test_jvm.sh. bb.edn no cambia.

## Validation

_List the checks required before this task can close._

- poly check
- bb lint
- suite completa en la JVM

## Done When

_Name the observable condition that makes the task complete._

poly info lista 36 componentes y 3 bases, poly check sale con 0 y ningún brick usa una librería que no declara.

FILE:instruccion
Cold-bundle de la tarea task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
