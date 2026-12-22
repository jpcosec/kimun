---
sldb:
  by: agent
  at: '2026-12-22T18:43:16Z'
  authority: generated
  via: save_document_payload
id: task-declarar-listas-rdf-en-formas-shacl-sh-or-sh-and-sh-xone-alternativepath-y-requires-en-declare-add-c
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-020320-suggestion-lo-que-specir-necesita-de-kimun-para-juzgar-un-store-de-sldb-contra-su-spec.md@73df0ca8
- desk/inbox/20261218-030547-suggestion-declare-add-context-crea-el-archivo-sin-require-y-nada-de-lo-que-se-agrega-resuelve.md@73df0ca8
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

# Declarar listas RDF en formas SHACL (sh:or, sh:and, sh:xone, alternativePath) y requires en declare add --context

## Rationale

_Explain why this task exists or the business driver behind it._

Al declarar (sh/NodeShape X {...}) un vector de mapas se vuelve varios valores y no una lista RDF, así que sh:or/sh:and/sh:xone sobre formas anónimas no se pueden escribir (pyshacl: ShapeLoadError) y una lista mixta en sh:alternativePath da session/bad-node. Además kimun declare add --to F --context C crea el archivo con un (ns C) vacío, así que formas con prefijos (rdf/, dcterms/, specir.onto/) no resuelven y se rechazan; specIR lo rodea con una forma semilla y kimun edit.

## Goal

_Describe the concrete result this task must produce._

Hay una forma de escribir una lista RDF en una declaración, y sh:or/sh:and/sh:xone y sh:alternativePath mixto funcionan; declare add --context acepta requires (--require vocab.rdf …) o los infiere de los prefijos de la forma. Se evalúa agregar varias formas por llamada (cada declare add evalúa el proyecto, unos 5 s) y el término que empieza con dígito (001-x) leído como número.

## Scope

_State what is in scope and what is out of scope._

components/declare, components/rdf (serialización de listas), bases/cli (declare add) y tests. Reproducción: kimun-plugin-specir scripts/migrate.sh.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declare

## Done When

_Name the observable condition that makes the task complete._

Test con una forma sh:or sobre formas anónimas que valida con pyshacl; test de declare add --context con requires que crea un archivo cuyas formas resuelven; bb lint y tests tocados en verde.
