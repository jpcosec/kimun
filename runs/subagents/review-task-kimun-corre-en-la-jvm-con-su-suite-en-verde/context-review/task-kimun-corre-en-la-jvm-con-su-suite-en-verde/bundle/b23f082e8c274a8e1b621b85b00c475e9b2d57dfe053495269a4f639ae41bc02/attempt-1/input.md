FILE:desk/tasks/task-kimun-corre-en-la-jvm-con-su-suite-en-verde.md
---
sldb:
  by: agent
  at: '2026-12-24T03:47:00Z'
  authority: generated
  via: save_document_payload
id: task-kimun-corre-en-la-jvm-con-su-suite-en-verde
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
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

# Kimun corre en la JVM con su suite en verde

## Rationale

_Explain why this task exists or the business driver behind it._

JP decidió el 2026-12-23 mover kimun a la JVM, como servicio si hace falta, y usar Polylith como lo define su guía; volver a Babashka se verá cuando esto esté probado y estable. Una corrida en copia (commit a73859e0) dio 9.935 comprobaciones buenas y 15 fallas en 5 archivos.

## Goal

_Describe the concrete result this task must produce._

La suite completa pasa en la JVM y sigue pasando en Babashka, con el mismo código.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/graph/src/kimun/graph/literal.cljc (iri-str? privada usada desde su interface), bases/cli/src/kimun/cli/commands/code.cljc (el worker de code eval se lanza con el ejecutable del proceso actual y supone bb), el error de --read-only que en la JVM llega como sci/error, bases/cli/test/kimun/cli/release_test.cljc, y un corredor de la suite en la JVM. Fuera: rendimiento, Datomic, distribución.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama feat/jvm. (1) iri-str? pasa a pública en kimun.graph.literal: su interface ya la expone. (2) Namespace nuevo kimun.cli.launch: arma el comando para abrir otro proceso de kimun según el host (java -cp … clojure.main -m NS en la JVM; bb como hoy en Babashka); lo usan commands/code.cljc (worker de code eval) y client.cljc (resident). (3) kimun.errors/wrap: un :sci/error cuya causa trae :type se informa con el tipo de la causa (:eval/read-only), igual que en Babashka. (4) release_test compara la versión del paquete sin suponer que el proceso del test es bb. (5) Corredor: scripts/test_jvm.sh reparte los namespaces en procesos paralelos (clojure -M:dev:test); las librerías que bb trae incluidas se declaran en versions.edn y en el deps.edn raíz. Fallan hoy: code2-test, grep-test, code-mode-mcp-test, release-test y repl-plugins-test. El servicio no entra.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- suite completa en la JVM con cero fallas

## Done When

_Name the observable condition that makes the task complete._

Las dos corridas completas terminan con cero fallas y cero errores.

FILE:instruccion
Cold-bundle de la tarea task-kimun-corre-en-la-jvm-con-su-suite-en-verde: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
