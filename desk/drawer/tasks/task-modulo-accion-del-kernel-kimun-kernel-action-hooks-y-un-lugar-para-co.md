---
id: task-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co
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

# Modulo Accion del kernel (kimun.kernel.action): hooks y un lugar para co

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261130-013814-suggestion-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261130-013814-suggestion-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Modulo Accion del kernel (kimun.kernel.action): hooks y un lugar para codigo ejecutable. JP, 2026-11-30: falta Accion en el kernel, con hooks y un placeholder para meter codigo ejecutable. La definicion a seguir es ~/proyectos/SLDB_1/sldb/docs/spec/abiertos/hooks.md, seccion Definicion. Un hook es un nodo con autor que lleva algo ejecutable, con relaciones a: que lo dispara (un cambio en algo anclado, un pedido de escritura, un cambio de estado de un nodo, o a mano), su condicion (una consulta Datalog; si no se cumple no corre) y su efecto (de menor a mayor: calcular, observar y anclar el resultado con huella, proponer un cambio, rechazar una escritura pedida). Corre antes o despues: antes de una escritura puede rechazarla, despues de un hecho reacciona. El modulo hace tres cosas y nada mas: evalua la condicion con Consulta, corre lo ejecutable por Puertos y registra el resultado como hecho con origen (:calculated u :observed, nunca :declared). Cuatro compuertas dichas en el nodo: condicion, autor (actua con la autoridad de quien lo declaro), alcance (solo calcular, escribir adentro, escribir afuera) y origen de lo producido. La persona en el medio: un efecto con consecuencia (escribir afuera, hablar por alguien) no se ejecuta, deja una proposicion :proposed que alguien declara o descarta; calcular y observar corren solos. Placeholder ejecutable: un def-hook declarado en kimun/*.clj cuyo cuerpo es Clojure evaluado en sci aislado (como las declaraciones), o un comando externo via un puerto nuevo (kimun.kernel.ports.exec) con alcance declarado. Dependencias segun el spec: Consulta y Sosten (mas base y ports). Puntos de enganche ya existentes: kimun.kernel.projection.write (antes de escribir), kimun.kernel.support (cambio detectado en lo anclado), ops.sdk (a mano). Un hook no corre por una consulta. Primer corte sugerido: def-hook, disparo a mano y antes-de-escribir, efectos calcular y rechazar, registro del resultado; observar/proponer y disparo por cambio de ancla despues.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
