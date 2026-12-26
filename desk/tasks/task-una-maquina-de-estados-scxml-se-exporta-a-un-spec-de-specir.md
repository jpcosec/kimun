---
sldb:
  by: agent
  at: '2026-12-26T19:35:57Z'
  authority: generated
  via: create_document
id: task-una-maquina-de-estados-scxml-se-exporta-a-un-spec-de-specir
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

# Una máquina de estados SCXML se exporta a un spec de specIR

## Rationale

_Explain why this task exists or the business driver behind it._

Reparto con legos del 2026-12-26 (K3). La máquina de work/flow está declarada con vocab.scxml, y exportarla hoy por una vista da 200 nodos ajenos y ninguna transición, porque la transición es un nodo y la notación espera una arista entre estados.

## Goal

_Describe the concrete result this task must produce._

Exportar una máquina declarada da un spec state de specIR con sus estados, su inicial, sus finales y sus transiciones con evento y condición.

## Scope

_State what is in scope and what is out of scope._

Dentro: la proyección de la máquina ya leída por el brick scxml, su cara en el SDK y en la CLI de export, y el aviso cuando una vista se cortó por su límite de nodos y la exportación no lleva todo. Fuera: importar specs, comparar specs, etiquetas y kind de las demás notaciones.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Partir de scxml/machine, que ya da la máquina como datos. 2) Escribir el spec con el mismo escritor y la misma comprobación de ida y vuelta que las vistas. 3) Lo que el tipo state no puede llevar sale en :lost, no se calla. 4) Aviso de vista cortada en el mismo lugar que decide lo perdido.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

work.flow/TaskLifecycle exporta 5 estados y 7 transiciones con su evento, sldb notations validate lo acepta, y exportar una vista cortada lo avisa.
