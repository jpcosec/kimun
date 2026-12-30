---
sldb:
  by: agent
  at: '2026-12-30T09:27:15Z'
  authority: generated
  via: create_document
id: task-una-guia-dice-como-declarar-una-wiki-en-kimun-y-la-ayuda-lleva-a-ella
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

# Una guía dice cómo declarar una wiki en kimun, y la ayuda lleva a ella

## Rationale

_Explain why this task exists or the business driver behind it._

Quien declara una wiki no descubre que existe wiki/core, cómo se monta, ni cómo se declara lo que afirma cada sección para que una contradicción salga de una consulta (JP, 2026-12-30: «no está siendo transparente»). kimun help start no lo nombra y el error de contexto no definido no dice cómo montar un paquete.

## Goal

_Describe the concrete result this task must produce._

Quien llega con una wiki en Markdown encuentra desde kimun help start, el README o el error una guía con un ejemplo entero que corre.

## Scope

_State what is in scope and what is out of scope._

Un documento en docs/, su test, la ayuda de start, el mensaje de contexto no definido, README e índice de docs. No cambia wiki/core.

## Implementation Path

_Outline the expected implementation route or affected surface._

Los bloques de la guía son la fuente: el test los extrae, arma el proyecto y comprueba la respuesta.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El test corre los bloques de la guía y obtiene el único choque del ejemplo; help start y el error nombran la guía o kimun.lock.edn.
