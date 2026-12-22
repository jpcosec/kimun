---
sldb:
  by: agent
  at: '2026-12-22T18:45:19Z'
  authority: generated
  via: save_document_payload
id: task-declaraciones-generadas-que-git-ignora-decidir-como-las-lee-kimun-y-documentarlo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-072036-unclear-c-mo-lee-kimun-algo-generado-que-git-ignora-lo-extra-do-del-c-digo.md@73df0ca8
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

# Declaraciones generadas que git ignora: decidir cómo las lee kimun y documentarlo

## Rationale

_Explain why this task exists or the business driver behind it._

specIR pregunta: file-scope (components/runtime/src/kimun/runtime/workspace.cljc:35) dice que los readers solo ven git ls-files, así que un archivo de declaraciones bajo kimun/ que git ignora (p. ej. kimun/specir/extraido.clj, escrito por una pasada de extracción) no existe para ellos. Lo extraído del código se recalcula y no debe versionarse; mientras no se sepa la forma prevista, specIR no mueve lo extraído fuera de git.

## Goal

_Describe the concrete result this task must produce._

Hay una respuesta única y documentada en su dueño: si un archivo de declaraciones ignorado por git se carga o no, y la forma prevista de que kimun lea algo generado y no versionado (entrada en kimun.include.edn que lo marque como generado, o carpeta de kimun para lo derivado); se implementa lo mínimo que haga falta.

## Scope

_State what is in scope and what is out of scope._

components/runtime/src/kimun/runtime/workspace.cljc (file-scope), kimun.include.edn, docs/v2/02 o 18 (dónde se documenta el alcance de lectura) y tests. Decisión de diseño: si cambia el principio de que solo se leen archivos de git, es del dueño.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.runtime.workspace-test

## Done When

_Name the observable condition that makes the task complete._

Test que fija el comportamiento (se carga o no se carga) para un archivo de declaraciones ignorado y, si hace falta, otro para el marcado como generado; la regla escrita en un solo doc; bb lint y tests tocados en verde.
