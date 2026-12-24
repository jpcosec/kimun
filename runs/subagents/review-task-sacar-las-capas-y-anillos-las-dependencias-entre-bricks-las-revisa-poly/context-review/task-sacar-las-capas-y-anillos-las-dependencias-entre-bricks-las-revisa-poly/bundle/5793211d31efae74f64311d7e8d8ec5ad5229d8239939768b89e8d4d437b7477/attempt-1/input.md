FILE:desk/tasks/task-sacar-las-capas-y-anillos-las-dependencias-entre-bricks-las-revisa-poly.md
---
sldb:
  by: agent
  at: '2026-12-24T04:40:52Z'
  authority: generated
  via: save_document_payload
id: task-sacar-las-capas-y-anillos-las-dependencias-entre-bricks-las-revisa-poly
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-poly-test-repl-de-development-y-poly-check-en-ci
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

# Sacar las capas y anillos: las dependencias entre bricks las revisa poly

## Rationale

_Explain why this task exists or the business driver behind it._

JP decidió el 2026-12-23 mover kimun a la JVM, como servicio si hace falta, y usar Polylith como lo define su guía; volver a Babashka se verá cuando esto esté probado y estable. La guía de Polylith dice que los componentes eliminan la necesidad de capas; kimun mantiene anillos, tablas a mano y :requires en cada brick.edn.

## Goal

_Describe the concrete result this task must produce._

No quedan capas ni anillos entre bricks: poly check revisa interfaces y ciclos, y el jar se arma desde projects/kimun.

## Scope

_State what is in scope and what is out of scope._

Dentro: scripts/check_rings.clj (queda solo lo que poly no cubre), brick.edn de components y bases y quienes los leen (components/pkg, bases/cli pkg, tests), la lista de rutas de bb jar, docs/v2/19-polylith.md y docs/v2/03-estandares-de-codigo.md. Fuera: los paquetes pkg.edn de quien usa kimun y partir bricks.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama feat/sin-capas, sobre la de poly test. Capas son el orden kernel < lib < ops < face y el :ring de brick.edn; los anillos de los paquetes de datos (pkg.edn) no cambian. (1) scripts/check_rings.clj pasa a scripts/check_code.clj: docstrings, librerías declaradas en el deps.edn del brick, bricks puros sin estado, tamaño, requiring-resolve, dueño del sync, :paths de bb.edn y manifiestos pkg.edn. (2) Se borran todos los brick.edn (también pods y adapters) y kimun.pkg.brick, que solo los leía. (3) scripts/project_paths.clj saca las rutas de projects/kimun/deps.edn; lo usan bb jar y los tests que arman un classpath a mano. (4) kimun/architecture.clj, bb arch y la cobertura agrupan por brick. (5) Se borra scripts/poly_move.clj, herramienta de una migración terminada, y de formal/lean/Kimun/Rings.lean la parte del kernel; queda la de paquetes. (6) Docs vigentes: 03, 19, README de docs y raíz, AGENTS.md, principios (solo la columna de cómo se cumple). Los borradores no se tocan.

## Validation

_List the checks required before this task can close._

- poly check
- bb lint
- bb test
- suite completa en la JVM
- bb jar

## Done When

_Name the observable condition that makes the task complete._

Ningún archivo vigente de código, script o doc declara capas o anillos entre bricks y el jar construido responde --version.

FILE:instruccion
Cold-bundle de la tarea task-sacar-las-capas-y-anillos-las-dependencias-entre-bricks-las-revisa-poly: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
