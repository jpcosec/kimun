FILE:desk/tasks/task-verificar-y-blindar-compilable-autonomo-con-babashka.md
---
sldb:
  by: agent
  at: '2026-11-27T05:45:52Z'
  authority: generated
  via: save_document_payload
id: task-verificar-y-blindar-compilable-autonomo-con-babashka
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/arquitectura-anillos-plugins.md
depends_on:
- task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd
pills: []
files:
- bb.edn
- scripts/release.clj
- test/kimun/cli/release_test.cljc
- test/kimun/cli/bundle_repl_test.cljc
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-first-release-ci-run-pod-published-version-tagged.md
---

# Verificar y blindar compilable autonomo con Babashka

## Rationale

_Explain why this task exists or the business driver behind it._

Asegurar que todo el sistema nuevo (anillos, kernel BD/REPL, plugins gobernados y tipado universal) empaqueta y ejecuta como bundle autonomo con Babashka (sesion-2026-11-27.md punto 4).

## Goal

_Describe the concrete result this task must produce._

Verificar y blindar bb jar y bb release --local-bb con pruebas de integracion sobre REPL en S-expressions, plugins gobernados del proyecto, tipado y pod de Tree-sitter en ambiente aislado.

## Scope

_State what is in scope and what is out of scope._

bb.edn, scripts/release.clj, test/kimun/cli/release_test.cljc, y prueba integral de empaquetado + suite completa.

## Implementation Path

_Outline the expected implementation route or affected surface._

Revisar inclusion de todos los nuevos namespaces/anillos en target/kimun.jar y el bundle linux-amd64 de bb release --local-bb. Agregar en test/kimun/cli/release_test.cljc (o bundle_repl_test.cljc) una prueba que ejecute bin/kimun '(summary)', bin/kimun plugins list, bin/kimun types check y un plugin gobernado desde kimun/plugins/ con PATH minimo.

## Validation

_List the checks required before this task can close._

- bb jar y bb release --local-bb --platforms linux-amd64 verdes
- Suite completa bb test con KIMUN_POD, bb lint, bb oracle, include check y prototypes/kimun-web verdes

## Done When

_Name the observable condition that makes the task complete._

El bundle compilado con Babashka corre REPL, plugins y tipado fuera del repo con todas las suites e invariantes en verde.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-verificar-y-blindar-compilable-autonomo-con-babashka: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

