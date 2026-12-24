FILE:desk/tasks/task-bb-test-corre-solo-lo-que-corre-en-babashka.md
---
sldb:
  by: agent
  at: '2026-12-24T22:15:50Z'
  authority: generated
  via: create_document
id: task-bb-test-corre-solo-lo-que-corre-en-babashka
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-servicio-y-cli.md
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

# bb test corre solo lo que corre en Babashka

## Rationale

_Explain why this task exists or the business driver behind it._

Desde c505d600 Babashka solo ejecuta la CLI cliente; los comandos corren en el servicio en la JVM. bb test sigue corriendo los tests de todos los componentes: duplica la suite de la JVM, alarga CI y obliga a que todo componente cargue en Babashka, lo que impide usar Datomic Local.

## Goal

_Describe the concrete result this task must produce._

bb test corre los tests de los bricks de projects/cli y los que comprueban scripts y empaquetado; la suite completa corre solo en la JVM con scripts/test_jvm.sh.

## Scope

_State what is in scope and what is out of scope._

Dentro: la tarea test de bb.edn, scripts/test_jvm.sh y scripts/test_jvm.clj (el modo ON=bb), .github/workflows/ci.yml, y los documentos que dicen qué corre bb test (docs/v2/03, 08, 19, README, docs/operacion-agentes.md). Fuera: cambiar código de componentes, borrar tests, y quitar bb lint, bb arch, bb oracle, bb test-python o bb release.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Obtener los bricks de projects/cli/deps.edn con scripts/project_paths.clj, sin lista a mano. 2) bb test corre los tests de esos bricks y los de projects/kimun/test que ejecutan scripts de bb (lint, architecture, versions); cada test excluido tiene que seguir corriendo en scripts/test_jvm.sh. 3) ON=bb de scripts/test_jvm.sh usa la misma selección. 4) En CI, el job test conserva lint, bb test, test-python, oracle, el adaptador semántico, el envoltorio Python y el paquete; el job jvm conserva la suite completa. Quitar del job test los pasos que ya nadie use. 5) Actualizar los documentos.

## Validation

_List the checks required before this task can close._

- bb test
- scripts/test_jvm.sh
- bb lint
- clojure -M:poly check
- bb test-python

## Done When

_Name the observable condition that makes the task complete._

bb test no carga ningún componente que no esté en projects/cli; la cantidad de tests de scripts/test_jvm.sh no baja; y el job test de CI termina en verde.

FILE:instruccion
Revisión en frío preflight de la tarea task-bb-test-corre-solo-lo-que-corre-en-babashka. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
