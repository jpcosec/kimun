---
id: task-kernel-en-ocho-modulos-y-retiro-del-store-viejo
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

# Kernel en ocho modulos y retiro del store viejo

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261128-195758-suggestion-kernel-en-ocho-modulos-y-retiro-del-store-viejo.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261128-195758-suggestion-kernel-en-ocho-modulos-y-retiro-del-store-viejo.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Los anillos de kimun (scripts/check_rings.clj) se cumplen, pero no son los ocho modulos del kernel que fija ~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modulos.md (Puertos, Grafo, Arboles, Consulta, Anclaje, Proyeccion, Sosten, Accion), objetivo declarado en docs/v2/principios.md. Hoy: (1) src/kimun/kernel tiene ~2300 lineas del store Merkle viejo (store, revision, mmap, route_tree, plan) que es 'rehacer git', diferido por el dueno, y que todavia usan cli y surface; (2) Consulta y Proyeccion viven como plugins de anillo 3 (views, notation) y Sosten tambien (support); (3) surface son 60 archivos sin frontera de modulo; (4) conviven tres modelos de datos (kernel.db, graph.model, store) y tres lenguajes de consulta. Falta disenar: el mapa namespace -> modulo, el orden de dependencias entre modulos como regla de check_rings, que hacer con los usos del store viejo (relacionado con task-retire-the-previous-store-once-declarations-replace-it del drawer) y como migrar sin romper la CLI.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
