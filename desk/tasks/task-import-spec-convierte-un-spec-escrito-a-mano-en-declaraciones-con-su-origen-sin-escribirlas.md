---
sldb:
  by: agent
  at: '2026-12-26T23:53:55Z'
  authority: generated
  via: create_document
id: task-import-spec-convierte-un-spec-escrito-a-mano-en-declaraciones-con-su-origen-sin-escribirlas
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

# import-spec convierte un spec escrito a mano en declaraciones con su origen, sin escribirlas

## Rationale

_Explain why this task exists or the business driver behind it._

Kimun exporta specs pero no puede leer uno hacia el grafo: un spec escrito a mano no se puede consultar ni cruzar con el código.

## Goal

_Describe the concrete result this task must produce._

Un spec state o component se convierte en declaraciones de kimun que el que llama decide si escribe.

## Scope

_State what is in scope and what is out of scope._

Dentro: función de solo lectura del SDK para state (al vocabulario vocab.scxml) y component. Fuera: escribir archivos, class y activity (después), sequence y deployment.

## Implementation Path

_Outline the expected implementation route or affected surface._

Función import-spec del grupo notation: devuelve las formas y el texto de declaraciones listos para declare add o assert-all!, el origen del spec con vocabularios que kimun ya trae y :lost con lo que no se pudo convertir.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Importar un spec, cargar las declaraciones y exportarlas da el mismo data para state y component en los casos de prueba; lo que no vuelve está en :lost; un tipo no soportado falla nombrándolo.
