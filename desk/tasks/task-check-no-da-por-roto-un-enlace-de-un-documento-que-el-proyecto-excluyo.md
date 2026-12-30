---
sldb:
  by: agent
  at: '2026-12-30T09:00:09Z'
  authority: generated
  via: create_document
id: task-check-no-da-por-roto-un-enlace-de-un-documento-que-el-proyecto-excluyo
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

# check no da por roto un enlace de un documento que el proyecto excluyó

## Rationale

_Explain why this task exists or the business driver behind it._

Una wiki guarda copias de fuentes externas en Markdown, y kimun check da error por cada [[enlace]] de esas copias. Declararlas en :exclude de kimun.include.edn no cambia nada (reproducido 2026-12-30 en un proyecto inventado): :exclude solo lo mira la parte de qué se versiona.

## Goal

_Describe the concrete result this task must produce._

Los [[enlaces]] de un documento que calza con :exclude no se informan como rotos, y check dice cuántos documentos dejó fuera por eso.

## Scope

_State what is in scope and what is out of scope._

La revisión de enlaces de components/doctor y la de components/search (lint-links-project), con sus tests y la ayuda. No cambia qué es un enlace ni la parte de reglas de check, que tiene otra tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

components/doctor/src/kimun/doctor/base.cljc, check-links: ya deja fuera history-roots; sumar los globs de :exclude con la función de components/include.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Con :exclude ["docs/externas/**"], check no da error por esa copia, sigue dando el de un documento no excluido, y el informe dice cuántos se dejaron fuera.
