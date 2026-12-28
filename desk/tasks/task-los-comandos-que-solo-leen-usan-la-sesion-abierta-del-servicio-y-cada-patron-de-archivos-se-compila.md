---
sldb:
  by: agent
  at: '2026-12-28T04:14:41Z'
  authority: generated
  via: create_document
id: task-los-comandos-que-solo-leen-usan-la-sesion-abierta-del-servicio-y-cada-patron-de-archivos-se-compila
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

# Los comandos que solo leen usan la sesión abierta del servicio y cada patrón de archivos se compila una vez

## Rationale

_Explain why this task exists or the business driver behind it._

En un clon de deskops, con el servicio caliente, stores health tarda 17 s: abre de nuevo el proyecto entero en cada llamada en lugar de usar la sesión que el servicio ya tiene. En las muestras de jstack, además, match-glob? rearma la misma expresión regular por cada archivo.

## Goal

_Describe the concrete result this task must produce._

stores health y los demás comandos de solo lectura responden con la sesión abierta, sin volver a leer el proyecto.

## Scope

_State what is in scope and what is out of scope._

detector/health, y los otros usos de with-project-session con :memory y :read-only (declare read, seen, sparql, vistas http) donde la respuesta sea la misma; match-glob? en typed-document. Fuera: search, el arranque en frío.

## Implementation Path

_Outline the expected implementation route or affected surface._

with-read-session en lugar de with-project-session; el patrón se compila una vez por llamada a linked-files.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

stores health en caliente baja de 17 s a menos de 3 s en el clon de deskops con la misma respuesta; tests de los comandos tocados, lint, arch y poly verdes.
