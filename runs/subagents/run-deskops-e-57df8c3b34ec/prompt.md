# Tarea task-z0-el-proyecto-de-ejemplo-y-las-preguntas-con-que-un-agente-nuevo-prueba-el-grafo-contextual para executor

Agente: deskops-e-57df8c3b34ec
Rama: deskops/deskops-e-57df8c3b34ec
Copia de trabajo: .worktrees/deskops-e-57df8c3b34ec
run_dir: runs/subagents/run-deskops-e-57df8c3b34ec

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T05:11:02Z'
  authority: generated
  via: create_document
id: task-z0-el-proyecto-de-ejemplo-y-las-preguntas-con-que-un-agente-nuevo-prueba-el-grafo-contextual
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- kimun-spec-grafo-contextual.md
- docs/v2/drafts/diseno-grafo-publicado-crab.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Z0: el proyecto de ejemplo y las preguntas con que un agente nuevo prueba el grafo contextual

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-28): la prueba final del plan es que un agente nuevo, sin contexto, lo use satisfactoriamente. Hoy no hay proyecto de ejemplo ni preguntas con respuesta esperada, así que ningún corte de código se puede dar por hecho (desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, fase Z).

## Goal

_Describe the concrete result this task must produce._

Un proyecto de ejemplo chico con el caso base de la propuesta (README y configuración que dicen OAuth en QA; la configuración pasa a SAML; después el README se corrige), como tres revisiones reproducibles, más las preguntas de cada corte Z1 a Z4 con su respuesta esperada y el encargo exacto que recibe el agente.

## Scope

_State what is in scope and what is out of scope._

Dentro: docs/v2/tests/agente-nuevo/ (el proyecto de ejemplo, un script que lo arma en un directorio temporal y lo lleva de una revisión a la siguiente, preguntas.md, encargo.md y resultado-base.md). Fuera: tocar código del producto; resolver lo que kimun hoy no pueda contestar.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (fase Z), kimun-spec-grafo-contextual.md §6 (caso base y pruebas), docs/v2/drafts/diseno-grafo-publicado-crab.md §4 y docs/v2 sobre cómo se declara un proyecto. Armar el proyecto con lo que kimun entiende hoy (declaraciones, anchorings, una regla de modo único en el contexto QA si kimun la puede expresar; si no, decir qué falta). El script crea el proyecto en un directorio temporal y aplica cada revisión. preguntas.md: por corte (Z1 lectura y tiempo, Z2 especulación, Z3 respaldo, Z4 lenguajes), la pregunta en lenguaje del dominio, sin nombrar comandos, y la respuesta esperada con el dato que la prueba. encargo.md: el texto exacto para el agente, que solo le da la ruta del proyecto y el binario de kimun y le pide contestar usando lo que kimun dice de sí mismo. resultado-base.md: correr hoy a mano, con el kimun del repo, lo que haría falta para contestar cada pregunta y anotar por pregunta si se puede, con qué comando y su salida, o qué falta.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/tests/agente-nuevo/preguntas.md
- test -f docs/v2/tests/agente-nuevo/encargo.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

El script arma el proyecto y sus tres revisiones desde cero; cada pregunta tiene respuesta esperada verificable; resultado-base.md dice, pregunta por pregunta, qué contesta kimun hoy con su comando y salida.

## Contexto

References:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- kimun-spec-grafo-contextual.md
- docs/v2/drafts/diseno-grafo-publicado-crab.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
