---
sldb:
  by: agent
  at: '2026-12-26T23:53:35Z'
  authority: generated
  via: create_document
id: task-spec-diff-compara-un-spec-de-specir-con-la-vista-actual-en-las-dos-direcciones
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

# spec-diff compara un spec de specIR con la vista actual en las dos direcciones

## Rationale

_Explain why this task exists or the business driver behind it._

export-check solo compara una vista consigo misma. No hay forma de saber si un spec versionado quedó atrás respecto del grafo, que es lo que legos necesita para detectar deriva.

## Goal

_Describe the concrete result this task must produce._

Una consulta dice qué está solo en el spec, qué está solo en la vista y qué cambió de valor.

## Scope

_State what is in scope and what is out of scope._

Dentro: función de solo lectura del SDK para state, component, class y activity, incluida la vista enfocada en una máquina SCXML. Fuera: comando nuevo de la CLI, corregir el spec o el grafo.

## Implementation Path

_Outline the expected implementation route or affected surface._

Función spec-diff del grupo notation del SDK, sobre read-spec y la misma vista que usa export-spec. Un nodo se empareja por su id de spec.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un spec recién exportado da diferencia vacía en los cuatro tipos; quitar o agregar un nodo, una relación o cambiar una etiqueta en cualquiera de los dos lados se nombra en el lado correcto.
