FILE:desk/tasks/task-tres-tests-dejan-de-abandonar-su-carpeta-temporal.md
---
sldb:
  by: agent
  at: '2026-12-25T01:21:08Z'
  authority: generated
  via: create_document
id: task-tres-tests-dejan-de-abandonar-su-carpeta-temporal
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/03-estandares-de-codigo.md
depends_on: []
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

# Tres tests dejan de abandonar su carpeta temporal

## Rationale

_Explain why this task exists or the business driver behind it._

Los tests de models, pdf y release crean su carpeta en /tmp sin borrarla: al 2026-12-24 había 887 carpetas suyas. docs/v2/03 dice que un test no deja nada fuera de su directorio temporal.

## Goal

_Describe the concrete result this task must produce._

Correr esos tres tests no deja carpetas nuevas en /tmp.

## Scope

_State what is in scope and what is out of scope._

Dentro: models_test, release_test y pdf_test, que pasan a usar temp-dir de test-util. Fuera: los tests que ya borran lo suyo.

## Implementation Path

_Outline the expected implementation route or affected surface._

Cambiar fs/create-temp-dir por kimun.test-util.interface/temp-dir en los tres.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh models-test pdf-test release-test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

Contar kimun-models-cli-*, kimun-bundle-home-* y kimun-pdf-cli-* en /tmp antes y después de correrlos da lo mismo.

FILE:instruccion
Revisión en frío preflight de la tarea task-tres-tests-dejan-de-abandonar-su-carpeta-temporal. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
