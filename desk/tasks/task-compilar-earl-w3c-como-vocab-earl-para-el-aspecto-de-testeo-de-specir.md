---
sldb:
  by: agent
  at: '2026-12-22T18:42:33Z'
  authority: generated
  via: save_document_payload
id: task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-080030-suggestion-compilar-earl-w3c-como-vocabulario-para-el-aspecto-de-testeo-de-specir.md@73df0ca8
depends_on:
- task-compilar-hydra-core-como-vocab-hydra-y-seguir-rdfs-subclassof-hasta-rdf-property-en-vocab-compile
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

# Compilar EARL (W3C) como vocab.earl para el aspecto de testeo de specIR

## Rationale

_Explain why this task exists or the business driver behind it._

specIR modela cada aspecto con el vocabulario del W3C cuando existe (decisión de JP 2026-12-18); para testeo es EARL (http://www.w3.org/ns/earl#). kimun no lo trae y el aspecto de testeo de specIR está en espera.

## Goal

_Describe the concrete result this task must produce._

kimun trae vocab.earl compilado como los demás vocabularios, con earl:TestCase, earl:Assertion, earl:TestResult, earl:outcome, earl:passed, earl:failed, earl:subject y earl:test, y su fila en docs/v2/17-estandares.md.

## Scope

_State what is in scope and what is out of scope._

resources/kimun/vocab (earl.clj y su fuente), components/rdf/test/kimun/rdf/vocab_test.cljc, docs/v2/17-estandares.md. Usa el compilador tal como quede tras la tarea de Hydra si ya está integrada.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf.vocab-test

## Done When

_Name the observable condition that makes the task complete._

vocab.earl cargable con los términos listados y verificado por test; fila de EARL en docs/v2/17; bb lint y bb test kimun.rdf.vocab-test en verde.
