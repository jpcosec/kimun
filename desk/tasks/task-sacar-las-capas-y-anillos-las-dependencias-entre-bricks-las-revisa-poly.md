---
sldb:
  by: agent
  at: '2026-12-24T03:45:09Z'
  authority: generated
  via: create_document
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
