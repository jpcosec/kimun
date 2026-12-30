---
sldb:
  by: agent
  at: '2026-12-30T09:01:04Z'
  authority: generated
  via: create_document
id: task-un-ancla-a-un-parrafo-que-tiene-un-enlace-resuelve-o-dice-que-bloque-hay-ahi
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

# Un ancla a un párrafo que tiene un [[enlace]] resuelve, o dice qué bloque hay ahí

## Rationale

_Explain why this task exists or the business driver behind it._

(at "a.md" ["Título"] {:type :paragraph :n 1}) queda sin resolver cuando ese párrafo contiene [[enlace]]: el lector de Markdown lo trata como :opaque. Es la forma de anclar solo la introducción de un artículo, y en una wiki casi todo párrafo lleva enlaces. La respuesta no dice por qué ni ofrece candidatos (reproducido 2026-12-30).

## Goal

_Describe the concrete result this task must produce._

Quien ancla un párrafo con enlaces lo logra, o la respuesta le dice qué tipo y número de bloque hay en ese lugar.

## Scope

_State what is in scope and what is out of scope._

components/markdown (anclas) y su mensaje en declare anchors y check. Las anclas ya escritas, su locator y su hash no cambian.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer primero por qué el perfil deja [[…]] fuera (docs/v2/04). Si contar ese párrafo como :paragraph corre los números de las anclas ya escritas, no hacerlo: dar el candidato {:type :opaque :n N} con su motivo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El caso de arriba resuelve o informa el bloque que hay; ninguna ancla que hoy resuelve cambia de lugar.
