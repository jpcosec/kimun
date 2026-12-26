---
sldb:
  by: agent
  at: '2026-12-26T18:16:06Z'
  authority: generated
  via: create_document
id: task-datalog-fuera-de-la-jvm-dice-que-necesita-el-servicio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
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

# Datalog fuera de la JVM dice que necesita el servicio

## Rationale

_Explain why this task exists or the business driver behind it._

Hallazgo de legos el 2026-12-26: en un proceso de Babashka, una vista {:query …} o (q …) de Datalog falla con «sci…reify cannot be cast to ThreadFactory», que no dice qué pasa ni qué hacer. Por decisión de JP del 2026-12-23 los comandos corren en el servicio de la JVM.

## Goal

_Describe the concrete result this task must produce._

Quien consulta con Datalog desde Babashka recibe un error de kimun que dice la causa y el camino.

## Scope

_State what is in scope and what is out of scope._

Dentro: el error tipado en el punto donde se abre la base, y su documentación. Fuera: hacer correr Datomic en Babashka.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Reproducir con bb. 2) Comprobar el host antes de crear los hilos de la base y lanzar un error del catálogo de components/errors. 3) Test en Babashka.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

En Babashka una consulta Datalog falla con un error tipado que nombra el servicio de la JVM; en la JVM nada cambia.
