---
sldb:
  by: agent
  at: '2026-12-30T19:56:36Z'
  authority: generated
  via: create_document
id: task-la-sesion-dice-que-archivos-calzo-cada-lectura-cuales-leyo-y-cuales-no-con-el-motivo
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

# La sesión dice qué archivos calzó cada lectura, cuáles leyó y cuáles no, con el motivo

## Rationale

_Explain why this task exists or the business driver behind it._

Un reading que falla en un archivo no se ve desde la sesión: solo lo dice kimun declare read. Legos (2026-12-30) leyó hiccup, 10 archivos quedaron fuera porque su lector daba un texto donde va un término, y la sesión mostró 2 definiciones y ningún error. Sin eso nadie puede afirmar que algo no existe ni dar un número.

## Goal

_Describe the concrete result this task must produce._

Quien consulta una sesión puede preguntar, por cada reading: qué archivos calzaron, cuáles se leyeron, cuáles no y por qué. Vale también tras refresh! y al reabrir con la base guardada.

## Scope

_State what is in scope and what is out of scope._

Una función de solo lectura en el SDK, disponible en eval, en CLI y para quien usa Kimun como librería, con los mismos datos que kimun declare read y sin releer los archivos. Incluye las carpetas de :sources. Un reading que no calza con ningún archivo también se dice. Fuera de alcance: cambiar qué cuenta como error.

## Implementation Path

_Outline the expected implementation route or affected surface._

La sesión ya guarda los errores en :reading-rows (project-session/core.cljc, keep-reading-rows!), y apply-incremental-files! los actualiza. Falta guardar qué calzó y ofrecerlo. Ver antes si alguna función del SDK ya puede llevarlo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests: un reading que falla en un archivo de tres dice los tres y el motivo del que falló; al corregirlo y hacer refresh! deja de salir; al reabrir con la base guardada responde lo mismo; una carpeta de :sources también. bb lint y bb test verdes.
