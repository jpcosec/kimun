---
id: task-compiladores-neutros-anillo-1-y-renderizado-subgrafo
status: ready_for_testing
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

`sldb/migrate` ya migra exports semánticos y nodos de conocimiento de SLDB, pero faltan compiladores neutros y deterministas que traduzcan `store.yaml`, definiciones de relaciones y reglas declarativas de SLDB a formas EDN puras evaluables por `kimun` sin filtrar YAML ni semántica externa en el kernel, así como una proyección determinista a Markdown a partir de subgrafos ya instanciados o compactados.

## Goal

1. Añadir en `kimun/packages/sldb/migrate/src/sldb/migrate.cljc` los compiladores deterministas neutros (`compile-store-yaml`, `compile-relations`, `compile-rules`), reportando en `:lost` todo constructo no mapeable sin abortar en silencio.
2. Añadir `project-subgraph->markdown` en `src/kimun/lib/models/classes.cljc` sobre datos puros de subgrafo/clases EDN.
3. Probar determinismo, evaluación real con `kimun.lib.declare.declare/read-project` y reporte de `:lost`.

## Validation

- `bb lint`: ok (144 files, 27 packages).
- `bin/kimun pkg check`: ok (27 packages, SHA-256 `sldb/migrate` actualizado en `pkg.edn`).
- `bin/kimun include check`: ok.
- `kimun.lib.models.classes-test`, `kimun.sldb-packages-test`, `sldb.migrate-test`: `Ran 17 tests containing 91 assertions. 0 failures, 0 errors.`
