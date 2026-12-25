FILE:desk/tasks/task-declaration-atribuye-lo-que-declara-una-funcion-importada-y-no-consulta-al-cargar.md
---
sldb:
  by: agent
  at: '2026-12-25T04:59:33Z'
  authority: generated
  via: create_document
id: task-declaration-atribuye-lo-que-declara-una-funcion-importada-y-no-consulta-al-cargar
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

# declaration atribuye lo que declara una función importada y no consulta al cargar

## Rationale

_Explain why this task exists or the business driver behind it._

El dueño decidió el 2026-12-25 cómo queda el evaluador único: una declaración no consulta la base mientras se carga, y un proyecto existente ve lo que hoy se pierde. Hoy kimun.declaration descarta sin aviso lo que declara una función auxiliar importada de otro archivo, ignora el :how y el :by del ns en las definiciones, y responde vacío a una consulta durante la carga.

## Goal

_Describe the concrete result this task must produce._

Lo que declara una función importada queda en el archivo que la llama, con la línea de la forma que la llama; las definiciones heredan :how y :by del ns; y una consulta durante la carga da el error :declare/query-at-load con archivo y línea.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration (core.cljc y project_test.cljc), el test de paridad de components/project-session y el borrador del análisis. Fuera: components/session, que cambia en la tarea del evaluador único.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/evaluador-unico. En core.cljc, el texto del archivo se evalúa forma por forma (sci/parse-next y sci/eval-form dentro de un eval-string+, que fija el namespace) y la línea de la forma en curso queda en :form-line del estado del archivo. La variable dinámica *evaluating* tiene ese estado mientras dura la carga: home la usa para mandar al archivo que llama lo que declara una función de otro archivo, y after-load para rechazar cada consulta. Las definiciones toman :ns-how y :ns-by del estado, como ya hacen las relaciones.

## Validation

_List the checks required before this task can close._

- bb lint
- scripts/test_jvm.sh kimun.declaration kimun.project-session kimun.source-reading
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

project_test.cljc comprueba el archivo, la línea y el autor de lo que declara una función importada, y el error de seis consultas durante la carga y de una hecha desde una función importada; parity_test.cljc comprueba que las definiciones heredan la procedencia en los dos evaluadores.

FILE:instruccion
Cold-bundle de la tarea task-declaration-atribuye-lo-que-declara-una-funcion-importada-y-no-consulta-al-cargar: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
