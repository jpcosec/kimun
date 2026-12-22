---
sldb:
  by: agent
  at: '2026-12-22T18:43:49Z'
  authority: generated
  via: save_document_payload
id: task-un-sh-node-que-falla-no-reporta-la-forma-anidada-como-resultado-propio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-093253-alert-un-sh-node-que-falla-reporta-tambi-n-la-forma-anidada-shacl-dice-uno-solo.md@73df0ca8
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

# Un sh/node que falla no reporta la forma anidada como resultado propio

## Rationale

_Explain why this task exists or the business driver behind it._

Alerta de specIR (2026-12-18): con (sh/node PieceNotDeprecated) dentro de la forma NoDependencyOnADeprecatedPiece, kimun da dos Violation (la correcta sobre piece-backend y otra de más sobre piece-legacy). Según SHACL Core §4.7.1 el resultado es uno solo; la forma anidada no agrega resultados (a lo sumo sh:detail). Eso hace parecer que estar deprecada ya es una violación.

## Goal

_Describe the concrete result this task must produce._

Los hallazgos de una forma usada por sh/node (y por sh/or, sh/not y sh/and) no salen como resultados propios del reporte; el resultado único tiene el foco y el valor correctos y como sourceShape la propiedad de la forma externa.

## Scope

_State what is in scope and what is out of scope._

components/rdf (validación de shapes y armado del reporte), components/rdf/test/kimun/rdf/shapes_test.cljc. Reproducción: piece-backend depends-on piece-legacy, con (owl/deprecated piece-legacy true).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf.shapes-test

## Done When

_Name the observable condition that makes the task complete._

Test con la forma del caso: exactamente un resultado (foco piece-backend, valor piece-legacy); idem con sh/or, sh/not y sh/and; bb lint y bb test kimun.rdf.shapes-test en verde.
