FILE:desk/tasks/task-read-project-recibe-las-consultas-por-parametro.md
---
sldb:
  by: agent
  at: '2026-12-24T21:19:32Z'
  authority: generated
  via: create_document
id: task-read-project-recibe-las-consultas-por-parametro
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

# read-project recibe las consultas por parámetro

## Rationale

_Explain why this task exists or the business driver behind it._

kimun.declaration evalúa cada archivo con consultas vacías (terms, q, d-q y las demás responden solo con lo del archivo). session necesita que los handlers, hooks y recetas consulten su base: sin poder pasarle las consultas, no puede apoyarse en declaration como único evaluador.

## Goal

_Describe the concrete result this task must produce._

read-project acepta :query-fns, un mapa de símbolo a función, y los archivos ven esas consultas en lugar de las vacías.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration (core.cljc y sus tests). Fuera: session, que todavía no la usa; read-project-affected y el grafo de declaraciones, que siguen igual; y decidir si una declaración puede consultar la base mientras se carga, que es del dueño.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/evaluador-unico. En core.cljc, make-ctx recibe query-fns y las pone sobre ro-query-fns en el namespace del archivo; q, d-q y d-pull reemplazan a ro-q, ro-dq y ro-dpull de kimun.declare.impl. evaluate-file y evaluate-seq las pasan desde las opciones de read-project. Las palabras que declaran (relation, at, files, generated, reading) siempre ganan, y las consultas no se exportan como funciones auxiliares del archivo. Con :query-fns no se lee ni se escribe el caché de evaluación, porque un handler guarda las funciones con que se evaluó y otro proyecto no debe recibirlas.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declaration kimun.project-session.parity-test
- scripts/test_jvm.sh kimun.declaration kimun.project-session.parity-test

## Done When

_Name the observable condition that makes the task complete._

En project_test.cljc, el handler de un comando llama a las consultas de quien lo evaluó, dos evaluaciones con consultas distintas y el mismo caché no se mezclan, y sin :query-fns responde lo mismo que antes.

FILE:instruccion
Cold-bundle de la tarea task-read-project-recibe-las-consultas-por-parametro: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
