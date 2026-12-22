---
sldb:
  by: agent
  at: '2026-12-22T18:43:38Z'
  authority: generated
  via: save_document_payload
id: task-exponer-validate-shapes-y-operational-value-a-los-comandos-de-plugin-con-kimun-check-context
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-020320-suggestion-lo-que-specir-necesita-de-kimun-para-juzgar-un-store-de-sldb-contra-su-spec.md@73df0ca8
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

# Exponer validate-shapes y operational-value a los comandos de plugin, con kimun check --context

## Rationale

_Explain why this task exists or the business driver behind it._

specIR juzga un store de sldb contra su spec con SHACL, pero un def-command no puede pedir el veredicto: validate-shapes y operational-value no están en kimun.declare.gate/vocabulary-symbols y shape-violations solo se conecta en los ganchos (en un comando devuelve []). Además kimun check A juzga cada hecho en su propio contexto, así que lo leído por specir.readers contra las formas de specir.onto sale unknown; con (operational-value id {:context "specir.onto"}) sale true.

## Goal

_Describe the concrete result this task must produce._

Un def-command de plugin puede pedir el veredicto SHACL (validate-shapes, operational-value); kimun check A acepta --context C para juzgar contra el contexto de las formas.

## Scope

_State what is in scope and what is out of scope._

components/declare (gate/vocabulary-symbols), components/ops/src/kimun/ops/sdk/{rdf,catalog}.cljc, bases/cli (comando check) y sus tests. Fuera de alcance: la guarda SCXML (tarea aparte).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declare

## Done When

_Name the observable condition that makes the task complete._

Test de un def-command que llama validate-shapes y obtiene el reporte; kimun check A --context C devuelve true/false y no unknown para el caso de specIR; bb lint y los tests tocados en verde.
