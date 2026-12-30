---
sldb:
  by: agent
  at: '2026-12-30T05:37:54Z'
  authority: generated
  via: create_document
id: task-q-contesta-en-pocos-milisegundos-cuando-un-lado-del-patron-esta-atado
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

# q contesta en pocos milisegundos cuando un lado del patrón está atado

## Rationale

_Explain why this task exists or the business driver behind it._

Legos midió 5 a 95 ms por consulta de q con varios patrones en bb y ejecuta decenas por pregunta. Cada patrón recorre todas las proposiciones aunque el sujeto u objeto venga atado. Medidas al final de /mnt/ssd/coordinacion/kimun/2026-12-29-repl-apos-y-escrituras.md; guion /mnt/ssd/proyectos/legos-lab/evid/medir-q.clj.

## Goal

_Describe the concrete result this task must produce._

q con un lado atado contesta cerca de 5 ms en bb con unas 9.000 proposiciones, con las mismas filas y proposiciones de hoy.

## Scope

_State what is in scope and what is out of scope._

Un índice de las proposiciones por relación, sujeto y objeto dentro de components/graph, usado por q con un mapa y con un vector. No agrega otro motor ni otra función pública, ni cambia lo que contesta.

## Implementation Path

_Outline the expected implementation route or affected surface._

components/graph/src/kimun/graph/db.cljc y hierarchy.cljc

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Respuestas idénticas a las de la versión sin índice en una comparación al azar que incluya jerarquía, :exact, literales y anclas; una consulta ve lo recién escrito y lo recién retirado; medidas antes y después de las cinco consultas de Legos
