FILE:desk/tasks/task-exponer-validate-shapes-y-operational-value-a-los-comandos-de-plugin-con-kimun-check-context.md
---
sldb:
  by: agent
  at: '2026-12-22T21:23:05Z'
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

components/declare/src/kimun/declare/gate.cljc (vocabulary-symbols), components/declare/src/kimun/declare/declare.cljc (make-ctx), bases/cli/src/kimun/cli/commands/evaluate.cljc (check-cmd), docs/v2/06-superficies-y-cli.md, y los tests bases/cli/test/kimun/cli/repl_plugins_test.cljc y bases/cli/test/kimun/cli/commands/evaluate_test.cljc. Fuera de alcance: la guarda SCXML (tarea aparte) y shape-violations, que sigue siendo solo de los ganchos.

## Implementation Path

_Outline the expected implementation route or affected surface._

Causa, reproducida el 2026-12-22: un def-command que llama (validate-shapes) u (operational-value id) falla al leer la declaración con declare/unresolved, porque los símbolos no están en gate/vocabulary-symbols; (list-files), que sí está, funciona.

1) Agregar validate-shapes y operational-value a vocabulary-symbols, y en make-ctx de declare.cljc una función inerte para cada uno, como list-files: validate-shapes (0 o 1 argumento) devuelve {:conforms true :results []} y operational-value (1 o 2) devuelve nil. Al ejecutar el comando, la sesión usa la función real del SDK (make-sdk-fns, ya pasada como :extra-fns). No cambian las funciones del SDK.

2) kimun check A --context C pasa {:context C} a operational-value; :context ya existe en operational-value-in. Sin --context todo queda igual. Un contexto sin formas que cubran el hecho sigue dando unknown.

Tests. repl_plugins_test: un proyecto con PersonShape (sh:targetClass Person, sh:path age, sh:minInclusive 0), bob de clase Person y (age bob -3); un comando devuelve el resultado de (validate-shapes) y se afirma conforms false y foco bob; otro devuelve (operational-value id) del hecho y se afirma false. evaluate_test: la relación age y los hechos en un archivo de contexto datos y PersonShape en otro de contexto formas; check bob da unknown para age, y check bob --context formas da false, y true con edad 3. Los tests que usan pySHACL se saltan si no está el adaptador, como en operational_value_test.cljc. En el doc 06, una frase sobre --context.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.cli.repl-plugins-test kimun.cli.commands.evaluate-test kimun.ops.operational-value-test
- bb test kimun.declare

## Done When

_Name the observable condition that makes the task complete._

Test de un def-command que llama validate-shapes y obtiene el reporte; kimun check A --context C devuelve true/false y no unknown para el caso de specIR; bb lint y los tests tocados en verde.

FILE:instruccion
Cold-bundle de la tarea task-exponer-validate-shapes-y-operational-value-a-los-comandos-de-plugin-con-kimun-check-context: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
