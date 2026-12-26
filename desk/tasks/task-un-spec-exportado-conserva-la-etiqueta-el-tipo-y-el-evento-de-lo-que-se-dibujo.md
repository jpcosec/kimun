---
sldb:
  by: agent
  at: '2026-12-26T23:53:15Z'
  authority: generated
  via: create_document
id: task-un-spec-exportado-conserva-la-etiqueta-el-tipo-y-el-evento-de-lo-que-se-dibujo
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

# Un spec exportado conserva la etiqueta, el tipo y el evento de lo que se dibujó

## Rationale

_Explain why this task exists or the business driver behind it._

Al exportar una vista a specIR la etiqueta sale del nombre del término, el tipo de componente no sale y el evento de una transición es el nombre de la relación. En la prueba de ida y vuelta de legos volvieron 3 a 4 de 11 hechos de un spec de estados y 2 a 3 de 9 de uno de componentes.

## Goal

_Describe the concrete result this task must produce._

El spec lleva lo que la vista dibujada ya sabe de cada nodo y de cada línea.

## Scope

_State what is in scope and what is out of scope._

Dentro: etiqueta desde el título declarado del término, kind desde lo que decide la notación, etiqueta y evento de una línea desde sus notas o su relación, en state, component, class y activity. Fuera: importar specs, miembros de clase, tipos de spec nuevos.

## Implementation Path

_Outline the expected implementation route or affected surface._

spec_export.cljc toma los valores de la vista ya resuelta por notation.cljc; spec_read.cljc los lee de vuelta y export-check los compara. Lo que sldb no acepte en un tipo se nombra en :lost.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test por tipo con título declarado, kind y evento que vuelven iguales, y sldb notations validate acepta los cuatro. Lo que no cabe sale en :lost.
