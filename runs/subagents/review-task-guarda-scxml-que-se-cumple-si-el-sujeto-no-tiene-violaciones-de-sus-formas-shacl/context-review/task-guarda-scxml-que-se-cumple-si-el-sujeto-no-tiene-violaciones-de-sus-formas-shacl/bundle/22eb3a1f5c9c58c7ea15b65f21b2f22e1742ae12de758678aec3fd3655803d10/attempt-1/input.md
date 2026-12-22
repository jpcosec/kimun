FILE:desk/tasks/task-guarda-scxml-que-se-cumple-si-el-sujeto-no-tiene-violaciones-de-sus-formas-shacl.md
---
sldb:
  by: agent
  at: '2026-12-22T21:43:19Z'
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

components/scxml/src/kimun/scxml/machine.cljc e interface.cljc (guarda), components/session/src/kimun/session/session.cljc (query-fns: scxml-transition y scxml-on-retract), bases/cli/src/kimun/cli/commands/evaluate.cljc solo si hace falta para que el mensaje nombre las formas, docs/v2/17-estandares.md (fila SCXML), y los tests components/scxml/test/kimun/scxml/machine_test.cljc y bases/cli/test/kimun/cli/commands/evaluate_test.cljc. Fuera de alcance: combinar en una transición la guarda SHACL con una consulta Datalog (sigue valiendo un solo cond), y las funciones scxml de ops/sdk/scxml.cljc, que la sesión tapa con las suyas.

## Implementation Path

_Outline the expected implementation route or affected surface._

Forma elegida: (scxml/cond t "conforms"). No agrega vocabulario: es otro valor de cond, junto a la consulta Datalog en EDN.

1) machine.cljc. read-cond de "conforms" devuelve {:conforms true}, sin hallazgo en check-machine. transition acepta un quinto argumento opts y on-retract un cuarto, opcionales; opts trae :shape-results, una función sin argumentos que devuelve los :results de validate-shapes. El evaluador sigue puro: no llama al motor, y solo invoca esa función si llega a una transición con esta guarda. Se cumple cuando ningún resultado con :severity "sh:Violation" tiene :focus igual al nombre del sujeto; sh:Warning y sh:Info no bloquean. Si hay violaciones, :why es {:nonconforming [formas]}, los :source-shape sin repetir y ordenados. Si no viene :shape-results, o la función lanza (por ejemplo, falta el adaptador semántico), :why es {:cond-error mensaje}: la transición se niega, nunca pasa sin juicio. Se juzga el grafo tal como está antes de la transición.

2) session.cljc. query-fns recibe el mapa extra-m de sus dos llamadores y, si trae validate-shapes (la función del SDK, ya inyectada como :extra-fns), pasa {:shape-results (fn [] (:results (validate-shapes)))} a transition y on-retract. Así kimun next --advance usa la guarda sin cambios en su lógica.

3) detector.cljc llama a transition y on-retract sin opts: una transición con esta guarda le sale bloqueada con :cond-error. Queda así a propósito.

Tests. machine_test, sin motor, con :shape-results fijo: conforme pasa; una sh:Violation del sujeto bloquea y nombra la forma; una de otro foco o un sh:Warning no bloquean; sin opts da :cond-error; check-machine no da hallazgos por "conforms". evaluate_test, con pySHACL y salto si falta el adaptador: proyecto con una máquina cuya transición implement lleva la guarda y una forma sh:targetClass con sh:minCount 1 sobre una propiedad; kimun next x --advance --event implement da exit 3 y :blocked nombra la forma; al declarar la propiedad, avanza. En la fila SCXML del doc 17, una frase sobre la guarda.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.scxml
- bb test kimun.cli.commands.evaluate-test
- bb test kimun.session

## Done When

_Name the observable condition that makes the task complete._

Test: una máquina con la guarda bloquea la transición con un sujeto que viola una forma y la deja pasar con uno que cumple; :blocked nombra las formas; bb lint y bb test kimun.scxml en verde.

FILE:instruccion
Cold-bundle de la tarea task-guarda-scxml-que-se-cumple-si-el-sujeto-no-tiene-violaciones-de-sus-formas-shacl: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
