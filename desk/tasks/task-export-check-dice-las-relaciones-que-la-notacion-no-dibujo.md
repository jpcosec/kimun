---
sldb:
  by: agent
  at: '2026-12-26T16:07:13Z'
  authority: generated
  via: create_document
id: task-export-check-dice-las-relaciones-que-la-notacion-no-dibujo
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

# export-check dice las relaciones que la notación no dibujó

## Rationale

_Explain why this task exists or the business driver behind it._

Al exportar una vista a un spec de specIR, la notación salta las relaciones que no conoce y export-check compara contra lo ya dibujado: un spec de estados salió sin sus dos transiciones, lost vino vacío y view export terminó con 0, aunque sldb rechaza ese spec. Visto en la investigación de specIR del 2026-12-26 (caso state-b). Pedido de JP en el reparto con legos.

## Goal

_Describe the concrete result this task must produce._

Quien exporta una vista sabe todo lo que no quedó en el spec, y un spec que perdió todas sus relaciones no se da por bueno.

## Scope

_State what is in scope and what is out of scope._

Dentro: export-spec, export-check, la proyección spec-export, view export, sus tests y docs/v2. Fuera: proyectar máquinas SCXML, conservar etiquetas, kind y eventos, e importar specs.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy con una máquina cuya relación es el nombre del evento. 2) lost incluye las relaciones que la notación saltó, separadas de las que se perdieron al releer. 3) view export falla cuando la vista tenía relaciones y el spec no tiene ninguna, y avisa cuando perdió algunas.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

En el caso state-b export-check nombra las dos transiciones perdidas y view export no termina con 0; una vista sin pérdidas sigue igual.
