---
id: task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-ker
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

# Arboles y Anclaje genericos: lo especifico de cada lenguaje sale del ker

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261130-013525-suggestion-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-ker.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261130-013525-suggestion-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-ker.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Arboles y Anclaje genericos: lo especifico de cada lenguaje sale del kernel a librerias. Hoy kimun.kernel.trees tiene el perfil SLDB-MD de Markdown (cst, cst_ast, profile, ast, inline, render, blocks), los localizadores de Clojure (clojure_anchors) y ast_compact (analisis, no arbol); kimun.kernel.anchoring.marks es especifico de Markdown. El spec de sldb (mecanismos/modulos.md) dice que Arboles vale para todo tipo de fuente y que el kernel casi nunca cambia: un lenguaje o perfil nuevo no puede tocar el kernel. Propuesta (JP pidio registrarla sin hacerla, 2026-11-30): kernel.trees = arbol generico (nodos y relaciones de estructura), direccion y huella de una parte, lectura via tree-sitter, y un registro de lenguajes (lector + forma de dar direcciones); kernel.anchoring ancla, comprueba y re-ancla sobre cualquier arbol via ese registro. Van a librerias: lib.markdown (cst, cst_ast, profile, ast, inline, render, blocks y la parte Markdown de marks), lib.clojure (clojure_anchors), lib.analysis (ast_compact). Lo dificil: invertir las llamadas directas de anchoring.declared y marks a Markdown y Clojure para que pasen por el registro. Relacionado: Arboles tiene dos caminos para Markdown (parser propio cst y tree-sitter cst_ast, mas blocks como tercera vista); unificarlos puede ir aqui o despues.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
