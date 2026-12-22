---
sldb:
  by: agent
  at: '2026-12-22T18:41:52Z'
  authority: generated
  via: save_document_payload
id: task-guarda-scxml-que-se-cumple-si-el-sujeto-no-tiene-violaciones-de-sus-formas-shacl
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-204624-suggestion-specir-pide-una-guarda-scxml-que-pregunte-si-el-sujeto-cumple-sus-formas-shacl.md@73df0ca8
depends_on:
- task-exponer-validate-shapes-y-operational-value-a-los-comandos-de-plugin-con-kimun-check-context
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

# Guarda SCXML que se cumple si el sujeto no tiene violaciones de sus formas SHACL

## Rationale

_Explain why this task exists or the business driver behind it._

specIR declara en SHACL qué exige cada clase para estar implementada y quiere que la transición implement de su máquina SpecLifecycle se bloquee si el sujeto no cumple: kimun next <id> --advance --event implement se negaría solo, sin repetir las reglas en Datalog. Hoy (scxml/cond t q) es solo una consulta Datalog.

## Goal

_Describe the concrete result this task must produce._

Una condición de transición (por ejemplo (scxml/cond t "conforms") o (kimun/guard-shapes t true)) que se cumple cuando el sujeto no tiene ninguna sh:Violation de las formas que lo apuntan; al negarse, :blocked dice qué formas fallaron, como hoy :cond-false.

## Scope

_State what is in scope and what is out of scope._

components/scxml (guardas), components/rdf/shapes (consulta por sujeto), tests de scxml. Depende de que los comandos puedan pedir SHACL (tarea de validate-shapes).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.scxml

## Done When

_Name the observable condition that makes the task complete._

Test: una máquina con la guarda bloquea la transición con un sujeto que viola una forma y la deja pasar con uno que cumple; :blocked nombra las formas; bb lint y bb test kimun.scxml en verde.
