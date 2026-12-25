FILE:desk/tasks/task-se-borra-el-evaluador-de-formas-de-session-repl.md
---
sldb:
  by: agent
  at: '2026-12-25T03:08:57Z'
  authority: generated
  via: create_document
id: task-se-borra-el-evaluador-de-formas-de-session-repl
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/analisis-declaraciones-y-lectores-db.md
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

# Se borra el evaluador de formas de session.repl

## Rationale

_Explain why this task exists or the business driver behind it._

session.repl es un tercer evaluador de formas: en producción solo se usa su lista de ayuda (help-entries), y lo demás lo llaman tests. Mantenerlo obliga a llevar d-q y d-pull a database en un lugar más.

## Goal

_Describe the concrete result this task must produce._

Queda un evaluador menos: las formas de la sesión las evalúa solo session.

## Scope

_State what is in scope and what is out of scope._

Dentro: session.repl, su interface y su test; help-entries, que usa bases/service/sdk; los tests de notation y views y el componente test-sdk que llaman a eval-form o eval-forms. Fuera: d-q, d-pull, el evaluador Datalog y el evaluador de declaraciones.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Mover help-entries a donde session describe su SDK, sin cambiar sus datos. 2) Pasar los tests que usan eval-form y eval-forms a la evaluación de la sesión. 3) Borrar lo demás. 4) Lo que solo comprobaba repl_test y sigue siendo comportamiento de la sesión, pasa a session_test.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

No queda session.repl ni su interface; sdk-catalog responde lo mismo que antes; ningún caso de test sobre comportamiento vigente se pierde.

FILE:instruccion
Revisión en frío preflight de la tarea task-se-borra-el-evaluador-de-formas-de-session-repl. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
