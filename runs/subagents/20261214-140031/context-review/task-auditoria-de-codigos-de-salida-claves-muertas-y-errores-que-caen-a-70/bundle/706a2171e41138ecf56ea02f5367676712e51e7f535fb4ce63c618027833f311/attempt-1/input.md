FILE:desk/tasks/task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70.md
---
sldb:
  by: agent
  at: '2026-12-14T14:00:16Z'
  authority: generated
  via: save_document_payload
id: task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- test/kimun/face/errors_exit_test.cljc
- runs/subagents/2026-12-14-exit-audit/result-summary.md
- b0cdb100
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Auditoria de codigos de salida: claves muertas y errores que caen a 70

## Rationale

_Explain why this task exists or the business driver behind it._

`kimun.face.errors/exit-by-namespace` declara ocho namespaces sin productor (`edges`, `find`, `index`, `links`, `query`, `route`, `sections`, `store`) y 211 tipos de error elevados en `src/` resuelven a exit 70 (inesperado), cuando varios son rechazos de entrada (`:db/invalid-name`, `:datalog/invalid-query`) o fallos de dependencia (`:datalevin/unavailable`). El contrato de 06 §1 los presenta como 3 o 5.

## Goal

_Describe the concrete result this task must produce._

Que cada tipo de error que `src/` eleva tenga un exit code deliberado en `exit-by-type`/`exit-by-namespace`/`exit-by-name`, y que las claves sin productor se retiren de `errors.cljc` y de la tabla de 06 §1.

## Scope

_State what is in scope and what is out of scope._

IN: `src/kimun/face/errors.cljc`, `docs/v2/06-superficies-y-cli.md` §1, tests de exits. OUT: cambiar el envelope, renombrar tipos de error, tocar `graph bad-object-kind` del residente.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Enumerar los tipos elevados con `grep -rhoE '(fail|raise|failure|err/raise|err/fail|out/failure) *:[a-z-]+/[a-z-]+' src/ | sort -u` y evaluar `exit-for` para cada uno (auditoria hecha el 2026-12-14: 211 tipos, los que caen a 70 se listan con ese script). 2) Decidir por familia (action, amend, datalog, db, datalevin, ...) si es rechazo (3), dependencia/capacidad (7) o error interno (70). 3) Retirar de `exit-by-namespace` las claves sin productor. 4) Test de tabla en `test/kimun/face/errors_exit_test.cljc` y tabla 06 §1 al dia.

## Validation

_List the checks required before this task can close._

- bb test
- bb lint
- bin/kimun include check

## Done When

_Name the observable condition that makes the task complete._

`bb test` verde, y un script de auditoria que recorre los tipos elevados en `src/` no encuentra ninguno fuera de los exits deliberados; `exit-by-namespace` sin claves muertas.

FILE:instruccion
Cold-bundle de la tarea task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb test
- bb lint
- bin/kimun include check

