---
id: task-ulid-descartado-retirar-puerto
status: superseded
summary: 'El dueño confirmó que ULID monotónico no es el ID requerido; nota archivada en drawer.'
tags:
- workspace:desk
- artifact:task
- architecture:kernel
current_node: ''
history:
- superseded
references: []
depends_on: []
pills: []
files:
- src/kimun/kernel/ports/ulid.cljc
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# ULID monotónico descartado (nota archivada en drawer)

## Rationale

El Board mantenía abierta la nota sobre monotonía en `src/kimun/kernel/ports/ulid.cljc` y la ausencia de un puerto Clock para `IdMinter`. El dueño aclaró el 2026-12-07 que el ULID monotónico no es el identificador que se necesita y pidió dejar el tema archivado en `desk/drawer/`.

## Goal

Registrar la decisión para que no siga apareciendo como pendiente activo en el `Board.md` ni se promueva trabajo de implementación sobre `IdMinter` / `Clock`.

## Scope

Solo registro documental en `desk/drawer/tasks/`. Si más adelante se decide retirar `src/kimun/kernel/ports/ulid.cljc`, abrir una tarea específica.

## Implementation Path

Ninguna: la nota no toca código. `src/kimun/kernel/ports/ulid.cljc` queda como está hasta que el dueño decida retirarlo.

## Done When

La decisión queda registrada en `desk/drawer/tasks/` y `Board.md` deja la nota marcada como `superseded`.
