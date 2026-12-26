---
sldb:
  by: agent
  at: '2026-12-26T15:17:13Z'
  authority: generated
  via: create_document
id: task-un-comando-repetido-sobre-un-proyecto-sin-cambios-no-rehace-la-sesion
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

# Un comando repetido sobre un proyecto sin cambios no rehace la sesión

## Rationale

_Explain why this task exists or the business driver behind it._

En la cuarta prueba de uso (2026-12-26), con un clon de deskops y el servicio ya caliente, fields get tardó 9,5 s aun repetido igual, graph node 9,7 s, search 11,5 s, rel y common 21 y 30 s y doctor 25 s, mientras eval tardó 0,23 s. El servicio usó 3,2 GB, con picos de 5,1 GB. No se sabe en qué fase se va el tiempo.

## Goal

_Describe the concrete result this task must produce._

Se sabe con mediciones en qué fase se va el tiempo de esos comandos y qué ocupa la memoria, y la causa principal está corregida.

## Scope

_State what is in scope and what is out of scope._

Dentro: fields get, graph node, models list, search, rel, common y doctor sobre el servicio residente, y la memoria que retiene. Fuera: la primera lectura en frío y cambiar de motor de base.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Medir por fases con perfilador o tiempos por función, antes de proponer nada. 2) Corregir la causa medida reutilizando la sesión que el servicio ya tiene mientras el proyecto no cambie, con la misma regla de vigencia que usa eval. 3) Volver a medir igual.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

fields get y graph node repetidos sobre el clon de deskops sin cambios tardan menos de 1 s en el servicio caliente, y tras cambiar un archivo o una declaración la respuesta ya es la nueva.
