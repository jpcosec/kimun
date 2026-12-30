---
sldb:
  by: agent
  at: '2026-12-30T19:57:46Z'
  authority: generated
  via: create_document
id: task-refresh-tras-editar-un-archivo-de-una-carpeta-externa-toma-lo-mismo-que-uno-del-proyecto-en-el-caso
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

# refresh! tras editar un archivo de una carpeta externa toma lo mismo que uno del proyecto en el caso de legos

## Rationale

_Explain why this task exists or the business driver behind it._

Legos midió en 82b2172d entre 0,56 y 1,6 s tras editar un archivo cuando hay un reading sobre :sources, y 43 a 170 ms sin cambios; en la medición de Kimun fueron 69 a 79 ms y 1,6 ms. Puede que su caso salga del atajo.

## Goal

_Describe the concrete result this task must produce._

Saber por qué el caso de legos es más lento y, si sale del atajo sin necesidad, que entre: menos de 300 ms tras editar un archivo.

## Scope

_State what is in scope and what is out of scope._

Reproducir con el guion de legos (rama lector-kimun, commit d4615311, runs/medidas/2026-12-30-carpeta/, solo lectura) y repartir el tiempo por fase antes de cambiar nada. Fuera de alcance: el tiempo del lector de legos.

## Implementation Path

_Outline the expected implementation route or affected surface._

Partir por refresh-fn y sync-files! en project-session/core.cljc. Separar evaluar el lector, deducir y escribir en la base.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un perfil por fase del caso de legos y, si había un camino lento evitable, un test que lo cubre. bb lint y bb test verdes.
