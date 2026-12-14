---
id: task-compiladores-neutros-anillo-1-y-renderizado-subgrafo
status: closed
summary: 'Compiladores neutros deterministas en sldb.migrate (store.yaml, relations, rules) con reporte de :lost y proyeccion determinista project-subgraph->markdown.'
tags:
- workspace:desk
- artifact:task
- area:sldb-migrate
- area:models
current_node: ''
history: []
references: []
depends_on: []
pills: []
files:
- kimun/packages/sldb/migrate/src/sldb/migrate.cljc
- kimun/packages/sldb/migrate/test/sldb/migrate_test.cljc
- src/kimun/lib/models/classes.cljc
- test/kimun/lib/models/classes_test.cljc
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Compiladores neutros en Ring 1 y renderizado de subgrafo

## Rationale

_Explain why this task exists or the business driver behind it._

`sldb/migrate` ya migra exports semánticos y nodos de conocimiento de SLDB, pero faltan compiladores neutros y deterministas que traduzcan `store.yaml`, definiciones de relaciones y reglas declarativas de SLDB a formas EDN puras evaluables por `kimun` sin filtrar YAML ni semántica externa en el kernel, así como una proyección determinista a Markdown a partir de subgrafos ya instanciados o compactados.

## Goal

_Describe the concrete result this task must produce._

1. Añadir en `kimun/packages/sldb/migrate/src/sldb/migrate.cljc` los compiladores deterministas neutros (`compile-store-yaml`, `compile-relations`, `compile-rules`), reportando en `:lost` todo constructo no mapeable sin abortar en silencio.
2. Añadir `project-subgraph->markdown` en `src/kimun/lib/models/classes.cljc` sobre datos puros de subgrafo/clases EDN.
3. Probar determinismo, evaluación real con `kimun.lib.declare.declare/read-project` y reporte de `:lost`.

## Scope

_State what is in scope and what is out of scope._

`kimun/packages/sldb/migrate/` (los compiladores y su test) y `src/kimun/lib/models/classes.cljc` con su test. Fuera: el kernel, la CLI y cualquier semántica externa a SLDB.

## Implementation Path

_Outline the expected implementation route or affected surface._

Compilar en `sldb.migrate` (`compile-store-yaml`, `compile-relations`, `compile-rules`) a datos EDN puros y proyectar el subgrafo en `classes` (`project-subgraph->markdown`); el reporte de lo no mapeable va en `:lost`, nunca en una excepción.

## Validation

_List the checks required before this task can close._

- `bb lint`: ok (144 files, 27 packages).
- `bin/kimun pkg check`: ok (27 packages, SHA-256 `sldb/migrate` actualizado en `pkg.edn`).
- `bin/kimun include check`: ok.
- `kimun.lib.models.classes-test`, `kimun.sldb-packages-test`, `sldb.migrate-test`: `Ran 17 tests containing 91 assertions. 0 failures, 0 errors.`

## Done When

_Name the observable condition that makes the task complete._

Los tres compiladores y la proyección son deterministas sobre la misma entrada, `:lost` nombra cada constructo que no se pudo mapear, y `kimun.lib.models.classes-test`, `kimun.sldb-packages-test` y `sldb.migrate-test` pasan (17 tests, 91 assertions, 0 failures).
