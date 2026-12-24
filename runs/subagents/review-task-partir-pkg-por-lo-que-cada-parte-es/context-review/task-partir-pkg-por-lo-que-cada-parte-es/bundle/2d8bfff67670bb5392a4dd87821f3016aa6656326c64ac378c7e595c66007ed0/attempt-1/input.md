FILE:desk/tasks/task-partir-pkg-por-lo-que-cada-parte-es.md
---
sldb:
  by: agent
  at: '2026-12-24T14:38:34Z'
  authority: generated
  via: create_document
id: task-partir-pkg-por-lo-que-cada-parte-es
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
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

# Partir pkg por lo que cada parte es

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks hasta que el repo sea un Polylith ordenado, protegido por poly. Un componente tiene un nombre que dice qué es; si dan ganas de partir su interface, lo que hay que partir es el componente.

## Goal

_Describe the concrete result this task must produce._

pkg queda solo con leer, resolver y verificar paquetes; lo demás son componentes propios.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/pkg, components/capabilities, sus tests y referencias. Los anillos 1 a 4 de los paquetes de datos se quedan: no son capas entre bricks. Fuera: cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/partir-pkg sobre main. manifest, resolver y governance quedan en pkg; contracts a package-contract; scaffold y create a package-scaffold; bridge y what_if a ontology-bridge; capabilities al componente capabilities, que ya existe. Las plantillas de texto de scaffold nombran interfaces: se actualizan también. Los tests se mueven con su código. Se actualizan las referencias en código, scripts, projects y docs vigentes (todo menos runs, desk, docs/v2/drafts y bitacora.md). Una interface es un namespace kimun.<brick>.interface o kimun.<brick>.interface.<sub>. No hay alias de compatibilidad. Si un corte forma un ciclo, se mueve la función que lo causa al brick dueño del tema y se anota.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

Ningún componente que salga de pkg tiene más de dos interfaces.

FILE:instruccion
Cold-bundle de la tarea task-partir-pkg-por-lo-que-cada-parte-es: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
