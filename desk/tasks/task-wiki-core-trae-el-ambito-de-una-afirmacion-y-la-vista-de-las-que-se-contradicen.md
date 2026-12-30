---
sldb:
  by: agent
  at: '2026-12-30T09:57:15Z'
  authority: generated
  via: save_document_payload
id: task-wiki-core-trae-el-ambito-de-una-afirmacion-y-la-vista-de-las-que-se-contradicen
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

# wiki/core trae el ámbito de una afirmación y la vista de las que se contradicen

## Rationale

_Explain why this task exists or the business driver behind it._

docs/guia-wiki.md hace que cada proyecto declare su propia relación de ámbito y copie una consulta larga para encontrar choques. Si cada uno la nombra distinto, la vista no sirve entre proyectos (pedido de legos, 2026-12-30). wiki-conflicts solo mira evidencia a favor y en contra de una misma afirmación.

## Goal

_Describe the concrete result this task must produce._

Un proyecto que monta wiki/core dice el ámbito de una afirmación con una relación del paquete y pregunta los choques con una vista del paquete, sin copiar la consulta.

## Scope

_State what is in scope and what is out of scope._

kimun/packages/wiki/core, su test y docs/guia-wiki.md. Tres relaciones opcionales de una Claim: scope (de qué mundo habla: actual, prototype, target, proposed; cada proyecto puede agregar), denied (niega lo que dice su relación) y limitedTo (el texto de lo que la limita: algunos, un ejemplo, una condición). Una prohibición no es una Claim sino una Rule. No cambia W1 a W11. Dos vistas: wiki-clashes (mismo ámbito) y wiki-scope-mixes (lo mismo con ámbito distinto, o dicho en un solo lado), pedida por la primera wiki que usó la guía.

## Implementation Path

_Outline the expected implementation route or affected surface._

Relación wiki.core/scope y esquema abierto de valores (actual, prototype, target); vista wiki-clashes: mismo sujeto, relación owl:FunctionalProperty, mismo contexto y ámbito, objetos distintos, con dónde se dice cada una. Una afirmación sin ámbito se compara solo con las que tampoco lo dicen.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El ejemplo de la guía usa la relación y la vista del paquete y da el mismo único choque; las afirmaciones sin ámbito no rompen ninguna forma de las que hoy pasan.
