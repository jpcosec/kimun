---
sldb:
  by: agent
  at: '2026-12-26T22:05:32Z'
  authority: generated
  via: create_document
id: task-con-la-maquina-ocupada-el-cliente-espera-a-que-el-servicio-arranque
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

# Con la máquina ocupada el cliente espera a que el servicio arranque

## Rationale

_Explain why this task exists or the business driver behind it._

El cliente da 60 s a un servicio nuevo para responder. En una máquina con carga 15 a 20 eso no alcanza: varias suites completas del 2026-12-26 fallaron por resident/unavailable en pruebas que solas pasan, y a un usuario le falla el comando aunque el servicio esté por arrancar.

## Goal

_Describe the concrete result this task must produce._

Un servicio que sigue cargando no se da por caído.

## Scope

_State what is in scope and what is out of scope._

Dentro: el plazo de arranque del cliente. Fuera: hacer más rápido el arranque.

## Implementation Path

_Outline the expected implementation route or affected surface._

El cliente ya detecta al instante un proceso que terminó, así que el plazo solo cubre un proceso vivo que no responde: subirlo a 180 s y decir en su docstring para qué sirve.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

La suite completa pasa con la máquina cargada sin fallos de arranque, y un servicio que muere al arrancar se sigue informando de inmediato.
