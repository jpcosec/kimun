FILE:desk/tasks/task-un-item-de-lista-no-se-rinde-como-linea-separadora.md
---
sldb:
  by: agent
  at: '2026-12-24T18:14:43Z'
  authority: generated
  via: create_document
id: task-un-item-de-lista-no-se-rinde-como-linea-separadora
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261224-011054-alert-render-de-markdown-un-tem-se-vuelve-una-l-nea-separadora.md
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

# Un ítem de lista no se rinde como línea separadora

## Rationale

_Explain why this task exists or the business driver behind it._

La nota desk/inbox/20261224-011054-alert-render-de-markdown-un-tem-se-vuelve-una-l-nea-separadora.md: un ítem cuyo texto es -- se escribe - --, que se lee como línea separadora, y la suite falla a veces.

## Goal

_Describe the concrete result this task must produce._

Lo que kimun escribe en Markdown se vuelve a leer igual también cuando el primer bloque de un ítem son guiones o una línea separadora.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/markdown (render y su test de ida y vuelta). Fuera: el parser y el resto del formato canónico.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama fix/item-separador. En render-item, si marcador y primera línea juntos se clasifican como separadora: el texto se escapa y una separadora se escribe ***. Casos fijos en roundtrip_test.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh kimun.markdown
- ON=bb scripts/test_jvm.sh kimun.markdown

## Done When

_Name the observable condition that makes the task complete._

Los casos fijos, simples y anidados, pasan la ida y vuelta, y la semilla 1798085140795 también.

FILE:instruccion
Cold-bundle de la tarea task-un-item-de-lista-no-se-rinde-como-linea-separadora: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
