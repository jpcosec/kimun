---
sldb:
  by: agent
  at: '2026-12-30T04:00:52Z'
  authority: generated
  via: create_document
id: task-q-une-varios-patrones-por-variables-y-dice-en-que-proposiciones-se-apoya-cada-fila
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

# q une varios patrones por variables y dice en qué proposiciones se apoya cada fila

## Rationale

_Explain why this task exists or the business driver behind it._

legos necesita preguntas unidas (qué piezas usa este agente) con las proposiciones que sostienen cada fila, en 100 ms y viendo lo recién escrito. sparql tarda 3 s tras cada escritura y no dice en qué se apoya; Datalog pide la JVM y legos corre en Babashka. Por eso legos escribió su propio buscador. q ya busca directo en las proposiciones y corre en los dos, pero de a un patrón. Casos en /mnt/ssd/coordinacion/kimun/2026-12-29-repl-apos-y-escrituras.md.

## Goal

_Describe the concrete result this task must produce._

Un pedido de varios patrones a q contesta filas con el valor de cada variable y las proposiciones que la sostienen.

## Scope

_State what is in scope and what is out of scope._

Extiende q, no agrega un motor: sin FILTER, UNION, negación ni agregados, que son de SPARQL y Datalog. El pedido de un patrón y el Datalog contestan igual que hoy.

## Implementation Path

_Outline the expected implementation route or affected surface._

graph.db/q y su puerta en session: un vector de mapas de patrón, donde un símbolo ?x es variable en :r, :a, :b y :context; la misma variable une patrones. Reusar match-node? y la resolución de nombres. Avisar relación desconocida, clave desconocida y :not-in-force igual que con un patrón.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Los casos reales de legos contestan lo mismo que sparql sobre el mismo grafo, con las proposiciones enteras; menos de 100 ms con unas 9.000 proposiciones, también en Babashka; tras escribir se ve lo nuevo; un patrón solo contesta igual que antes; documentado en el catálogo de eval.
