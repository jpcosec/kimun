FILE:desk/tasks/task-session-carga-los-archivos-con-declaration.md
---
sldb:
  by: agent
  at: '2026-12-25T05:57:14Z'
  authority: generated
  via: create_document
id: task-session-carga-los-archivos-con-declaration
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

# session carga los archivos con declaration

## Rationale

_Explain why this task exists or the business driver behind it._

Hay dos evaluadores del mismo lenguaje: kimun.declaration lee los archivos y kimun.session los vuelve a evaluar por su cuenta para llenar la base, con otras reglas. Un archivo que uno rechaza el otro lo acepta, y cada archivo se evalúa dos veces al abrir un proyecto.

## Goal

_Describe the concrete result this task must produce._

Los archivos se evalúan solo en kimun.declaration; session dice en la base las ops que resultan y guarda las funciones de comandos y hooks.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration, components/session (load-sources!, ensure-vocab!, open, reload!), la opción :eval-cache que pasa components/project-session, sus tests y el borrador del análisis. Fuera: eval!, que sigue con sus macros hasta la tarea del evaluador único; la publicación y el almacén.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/session-aplica. En declaration: read-sources devuelve los resultados de todos los archivos evaluados, vocabularios primero, en modo estricto o tolerante; ops convierte un resultado en ops de graph.db/transact; la opción :after-load recibe lo que un handler o un hook declara cuando corre; un resultado sin funciones propias se comparte en el caché de evaluación aunque se pasen consultas. En session: load-sources! y ensure-vocab! usan las dos, say-results aplica las ops por archivo y omite los vocabularios ya cargados, keep-functions guarda las funciones, y los pasos de sesión repiten ops. Se borra el evaluador de archivos de session y su caché de vocabularios en disco. parity_test.cljc pasa a applied_test.cljc.

## Validation

_List the checks required before this task can close._

- bb lint
- scripts/test_jvm.sh
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

applied_test.cljc comprueba que la base de la sesión dice lo mismo que los archivos de este proyecto y que cada forma del lenguaje, que 19 archivos inválidos dan el mismo error en los dos lados, y que un archivo sin funciones no se evalúa otra vez; view_test.cljc comprueba que un handler consulta y declara en su propia sesión.

FILE:instruccion
Cold-bundle de la tarea task-session-carga-los-archivos-con-declaration: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
