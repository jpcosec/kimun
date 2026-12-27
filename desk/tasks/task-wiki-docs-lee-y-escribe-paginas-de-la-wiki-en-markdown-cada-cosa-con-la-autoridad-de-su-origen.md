---
sldb:
  by: agent
  at: '2026-12-27T04:10:38Z'
  authority: generated
  via: create_document
id: task-wiki-docs-lee-y-escribe-paginas-de-la-wiki-en-markdown-cada-cosa-con-la-autoridad-de-su-origen
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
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

# wiki/docs lee y escribe páginas de la wiki en Markdown, cada cosa con la autoridad de su origen

## Rationale

_Explain why this task exists or the business driver behind it._

wiki/core tiene las clases y formas de una wiki, pero sus páginas en Markdown no entran al grafo ni se pueden generar.

## Goal

_Describe the concrete result this task must produce._

Una página Markdown de Decision, Rule, Question o Guide se lee como proposiciones observadas y ancladas, convive con lo declarado en kimun/*.clj, y una página se puede generar desde el grafo.

## Scope

_State what is in scope and what is out of scope._

Paquete nuevo kimun/packages/wiki/docs (anillo 3) sobre wiki/core, con sus tests, y docs/v2/06. No cambia el kernel ni wiki/core, no fija rutas de proyecto y no exige reescribir páginas existentes.

## Implementation Path

_Outline the expected implementation route or affected surface._

def-projection por clase sobre las formas de wiki/core, con typed-document; el proyecto que lo usa declara qué archivos son de qué clase.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Ida y vuelta byte a byte al reescribir el mismo valor; editar un campo cambia solo sus líneas; lo observado lleva :how observed y su ancla y lo declarado el suyo; un choque entre página y declaración se ve con las dos procedencias; una página fuera de plantilla se puede anclar sin tocarla; toda pérdida se informa.
