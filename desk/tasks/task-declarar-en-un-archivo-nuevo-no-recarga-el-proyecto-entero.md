---
sldb:
  by: agent
  at: '2026-12-30T00:21:48Z'
  authority: generated
  via: create_document
id: task-declarar-en-un-archivo-nuevo-no-recarga-el-proyecto-entero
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

# Declarar en un archivo nuevo no recarga el proyecto entero

## Rationale

_Explain why this task exists or the business driver behind it._

legos midió (2026-12-29, 9.214 proposiciones) 2,5–2,8 s para un assert-all! que crea un archivo de declaraciones y 0,1 s sobre uno que ya existe. add-declaration! ya tiene un camino sin recarga (leaf-inc?), pero exige que el archivo exista.

## Goal

_Describe the concrete result this task must produce._

Que assert-all!, assert! y declare-add! que crean un archivo de declaraciones simple cuesten lo mismo que agregar a uno existente, con la sesión igual a la que deja una recarga completa.

## Scope

_State what is in scope and what is out of scope._

components/project-writer/src/kimun/project_writer/declaration.cljc y tests. No cambia reload-fn ni lo que se edita o borra a mano.

## Implementation Path

_Outline the expected implementation route or affected surface._

Extender leaf-inc? al archivo nuevo, aplicando también lo que la carga completa dice del contexto nuevo; cuando el caso no es simple, sigue la recarga completa.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test compara la sesión tras crear un archivo con la misma sesión recargada; otro comprueba que no hubo recarga; los casos no simples siguen recargando; hay medición antes y después.
