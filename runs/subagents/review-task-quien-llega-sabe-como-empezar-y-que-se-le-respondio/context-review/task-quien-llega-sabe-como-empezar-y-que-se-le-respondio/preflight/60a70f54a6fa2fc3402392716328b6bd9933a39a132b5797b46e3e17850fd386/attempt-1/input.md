FILE:desk/tasks/task-quien-llega-sabe-como-empezar-y-que-se-le-respondio.md
---
sldb:
  by: agent
  at: '2026-12-25T10:47:32Z'
  authority: generated
  via: create_document
id: task-quien-llega-sabe-como-empezar-y-que-se-le-respondio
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

# Quien llega sabe cómo empezar y qué se le respondió

## Rationale

_Explain why this task exists or the business driver behind it._

En la prueba de uso del 2026-12-25 la ayuda de cualquier comando repite la ayuda global de 11 KB, nada dice cómo empezar con un proyecto que no tiene declaraciones, declare read no dice cuántos documentos leyó, y la misma persona firma con dos nombres según el comando. Además varios docs vigentes nombran bricks y archivos que ya no existen.

## Goal

_Describe the concrete result this task must produce._

Con la ayuda, el README y las respuestas basta para empezar en un proyecto existente y saber qué leyó kimun.

## Scope

_State what is in scope and what is out of scope._

Dentro: ayuda de la CLI, README, el resumen de declare read, el actor por defecto, y las menciones muertas en docs vigentes. Fuera: quitar datos de respuestas que otros consumen, comandos nuevos que escriban archivos, y cambiar el formato de salida por defecto.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) kimun GRUPO --help y kimun GRUPO SUB --help muestran solo eso, desde la misma tabla que ya describe los comandos. 2) Un comando desconocido como init dice cómo se empieza. 3) El README explica en pocas líneas cómo empezar con un proyecto existente, comprobado corriéndolo. 4) declare read suma cuántos documentos leyó y cuántos fallaron. 5) Una sola función decide el actor. 6) Corregir las menciones muertas en docs/v2 vigentes.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Cada comando muestra su propia ayuda; el camino del README para un proyecto existente corre tal cual; add y remove firman igual; ningún doc vigente nombra un brick o archivo que no existe.

FILE:instruccion
Revisión en frío preflight de la tarea task-quien-llega-sabe-como-empezar-y-que-se-le-respondio. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
