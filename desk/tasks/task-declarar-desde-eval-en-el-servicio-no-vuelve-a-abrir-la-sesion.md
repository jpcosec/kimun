---
sldb:
  by: agent
  at: '2026-12-30T12:56:20Z'
  authority: generated
  via: create_document
id: task-declarar-desde-eval-en-el-servicio-no-vuelve-a-abrir-la-sesion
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

# Declarar desde eval en el servicio no vuelve a abrir la sesion

## Rationale

_Explain why this task exists or the business driver behind it._

legos midió (2026-12-30, 8.575 proposiciones, máquina cargada) 37 a 40 s para un assert! por el servicio residente, en un archivo nuevo o en uno existente; una consulta toma 1,3 a 2 s. Leyendo el código: al terminar un eval que cambió declaraciones, sync-after-command! ve otro árbol de declaraciones y update-session-for-files! abre el proyecto entero otra vez, aunque la sesión ya tenga lo escrito. declare add no pasa por ahí: suma lo nuevo a la sesión abierta. Un consumidor debe entrar por el servicio (18-superficie-para-consumidores.md), así que esta es su vía de escritura.

## Goal

_Describe the concrete result this task must produce._

assert! y assert-all! por el servicio toman menos de 1 s en un proyecto de unas 9.000 proposiciones, contando el comando, en un archivo existente y en uno nuevo.

## Scope

_State what is in scope and what is out of scope._

workspace (sincronizar después de un comando), service, project-session y project-writer si hace falta. La sesión queda igual que al abrir de nuevo: proposiciones, relaciones, vistas, formas, errores y avisos. No cambia lo que se escribe en el archivo.

## Implementation Path

_Outline the expected implementation route or affected surface._

Primero perfilar y confirmar la causa. Después, que la sesión diga qué archivos de declaraciones ya tiene aplicados, con su contenido, como ya hace con los demás archivos (:synced-files), y que sync-after-command! solo reabra si queda algo sin aplicar o algo que otros requieren. Un cambio hecho a mano entre comandos sigue como hoy.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test por el servicio compara la sesión tras assert! con una abierta de nuevo, en archivo existente, archivo nuevo, archivo que otro requiere y :replaces; una edición a mano durante el comando no se pierde; tiempos antes y después medidos.
