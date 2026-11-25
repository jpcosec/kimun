FILE:desk/tasks/task-comparar-taskdoc-con-sldb.md
---
sldb:
  by: agent
  at: '2026-11-25T05:38:39Z'
  authority: generated
  via: save_document_payload
id: task-comparar-taskdoc-con-sldb
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- scripts/deskops_compare.py
- tests/test_deskops_compare.py
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-compare-declare-about-with-the-sldb-edge-index-on-the-desk.md
---

# Comparar TaskDoc con SLDB

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Comparar TaskDoc con SLDB

## Scope

_State what is in scope and what is out of scope._

Construir una herramienta modular en Python (`scripts/deskops_compare.py`, sin acoplar nada de deskops dentro de `src/kimun/`) con pruebas unitarias en `tests/test_deskops_compare.py` que compare, sobre una copia temporal en solo lectura de `/mnt/ssd/proyectos/SLDB_1/deskops/desk` usando los 13 lectores de `runs/subagents/2026-11-16-lectores-desk/readers/`, los documentos de la familia `TaskDoc` (`desk/tasks/**/task-*.md`): `id`, `depends_on` (conjunto normalizado con `ref_id`) y `current_node` (normalizado con `ref_id`) entre `bin/kimun declare read --format json` y la extraccion/store de SLDB, clasificando por separado cualquier archivo cuyo frontmatter contenga lineas en blanco.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Crear `scripts/deskops_compare.py` separando funciones puras (`normalize_ref`, `has_blank_line_in_frontmatter`, `extract_kimun_tasks`, `extract_sldb_tasks`, `compare_task_maps`) del CLI de ejecucion sobre una copia `mktemp -d`. 2. Crear `tests/test_deskops_compare.py` probando normalizacion (`RitualDoc:x`, `doc:TaskCodeDoc:y@sha256:...`), diffs de `depends_on`/`current_node`, tareas faltantes y deteccion de lineas en blanco en frontmatter. 3. Ejecutar contra una copia `mktemp -d` de `/mnt/ssd/proyectos/SLDB_1/deskops/desk` (sin escribir jamas en `SLDB_1`, usando `flock /tmp/kimun-bb.lock` + `memcap 3` al invocar `bin/kimun`), guardar `counts.json`, `diff.json` y `REPORT.md` en `runs/subagents/2026-11-25-comparar-taskdoc/` y borrar el directorio temporal exacto creado.

## Validation

_List the checks required before this task can close._

- python3 -m unittest discover -s tests -p 'test_*.py' (0 fallos)
- Ejecucion en copia temporal de /mnt/ssd/proyectos/SLDB_1/deskops/desk generando runs/subagents/2026-11-25-comparar-taskdoc/{REPORT.md,counts.json,diff.json} y verificando git -C /mnt/ssd/proyectos/SLDB_1/deskops status intacto
- bb lint, bb oracle y bin/kimun include check limpios

## Done When

_Name the observable condition that makes the task complete._

scripts/deskops_compare.py y tests/test_deskops_compare.py pasan unittest, y runs/subagents/2026-11-25-comparar-taskdoc/ contiene el conteo y diff por archivo explicando cada discrepancia.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-comparar-taskdoc-con-sldb: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

