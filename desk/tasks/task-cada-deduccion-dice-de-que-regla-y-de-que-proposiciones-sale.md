---
sldb:
  by: agent
  at: '2026-12-30T05:29:20Z'
  authority: generated
  via: create_document
id: task-cada-deduccion-dice-de-que-regla-y-de-que-proposiciones-sale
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

# Cada deducción dice de qué regla y de qué proposiciones sale

## Rationale

_Explain why this task exists or the business driver behind it._

El razonador agrega hechos con :by "owlrl …" y sin decir la regla ni las premisas. Legos las reconstruye por su cuenta (legos.ask closure/premises) y es trabajo del razonador de kimun. Casos en /mnt/ssd/coordinacion/kimun/2026-12-29-repl-apos-y-escrituras.md, punto 3.

## Goal

_Describe the concrete result this task must produce._

Toda proposición deducida por reason trae la regla OWL RL que la da y los ids de las proposiciones que son sus premisas, o dice que no se sabe explicar.

## Scope

_State what is in scope and what is out of scope._

Adaptador semántico (op reason) y brick reasoner; la proposición guarda regla y premisas, y sobreviven a cerrar y abrir. No cambia qué se deduce ni agrega otro razonador.

## Implementation Path

_Outline the expected implementation route or affected surface._

adapters/semantic/kimun_semantic/ops.py; components/reasoner; claves de la proposición en components/graph

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Subclase, dominio e inversa dan la regla y sus dos premisas; una cadena de deducciones llega sin círculos a hechos afirmados; las deducciones son las mismas de antes; medido el costo en un grafo de unas 9.000 proposiciones
