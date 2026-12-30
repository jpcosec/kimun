---
sldb:
  by: agent
  at: '2026-12-30T10:19:15Z'
  authority: generated
  via: create_document
id: task-una-deduccion-por-cadena-de-propiedades-dice-su-regla-y-sus-premisas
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

# Una deducción por cadena de propiedades dice su regla y sus premisas

## Rationale

_Explain why this task exists or the business driver behind it._

Lo que (reason) deduce con owl/propertyChainAxiom sale sin :rule ni :premises (caso de legos, 2026-12-30: una definición hecha con una macro de otro archivo). El explicador solo conoce reglas con un número fijo de premisas, y una cadena tiene tantas como eslabones diga su lista.

## Goal

_Describe the concrete result this task must produce._

Una deducción por cadena trae :rule "prp-spo2" y :premises: el axioma y una proposición por eslabón, en el orden de la cadena.

## Scope

_State what is in scope and what is out of scope._

El explicador de adapters/semantic (ops.py) y los tests de components/reasoner. No cambia lo que se deduce ni las otras reglas. La velocidad del cierre no es de esta tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

Al armar las reglas de un grafo, sacar una por cada propertyChainAxiom con su lista ya leída, y pasarla al mismo buscador que usan las demás.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Cadenas de dos y tres eslabones, con premisas de archivos distintos, traen regla y premisas en orden; una premisa que a su vez se dedujo también vale; el tiempo de (reason) en un grafo sin cadenas no sube (medido).
