---
id: task-sacar-del-kernel-lo-que-no-es-kernel-jp-lo-aprobo-para-registrar-2026
status: deferred
summary: ''
tags:
- source:inbox
current_node: ''
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Sacar del kernel lo que no es kernel (JP lo aprobo para registrar, 2026-

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261130-013800-suggestion-sacar-del-kernel-lo-que-no-es-kernel-jp-lo-aprobo-para-registrar-2026.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261130-013800-suggestion-sacar-del-kernel-lo-que-no-es-kernel-jp-lo-aprobo-para-registrar-2026.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Sacar del kernel lo que no es kernel (JP lo aprobo para registrar, 2026-11-30; no hacerlo aun). Uso medido por grep sobre src/ el 2026-11-30: (1) kimun.kernel.base.envelope (sobres {ok,data,warnings}) solo lo usan face.* y ops.plugins -> face. (2) kimun.kernel.ports.author (quien firma, leido de git config) solo lo usan face.cli, face.http y ops.sdk -> ops; el kernel guarda :by, averiguar quien escribe es de cada entrada. (3) kimun.kernel.query.views lo usan lib.notation y ops.sdk -> lib.views; principio 5: un eje es una consulta declarada, no pieza del nucleo. (4) kimun.kernel.query.traversal solo face.cli y ops.sdk -> lib.views. (5) kimun.kernel.query.model y query.graph (grafo en memoria, segundo modelo de datos) -> lib.views o lib.analysis; node-id pasa a kimun.kernel.base.ref porque kernel.support lo usa; con eso Consulta queda con un solo lenguaje (Datalog), como pide el spec. Dudoso, no mover sin separar antes: kimun.kernel.graph.types mezcla tipado con la convencion de jerarquia por puntos (hecho calculado), y kernel.graph.db la usa al comparar terminos. Resultado buscado: kernel = base (err, canon, ref), ports, graph, query (Datalog), trees (generico; ver task-arboles-y-anclaje-genericos...), anchoring, projection, support, action. Validacion: bb lint con las reglas de check_rings sin entradas nuevas en pending-crossings, bb test, bb oracle, bridge, vitest, e2e.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
