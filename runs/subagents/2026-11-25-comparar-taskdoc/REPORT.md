# Comparacion `TaskDoc` (Kimun `declare read` vs SLDB)

Ejecucion de `scripts/deskops_compare.py` sobre una copia temporal aislada (`tempfile.mkdtemp(prefix="kimun-deskops-cmp-")`) de `/mnt/ssd/proyectos/SLDB_1/deskops` (`desk/` y `.sldb/`), con los 13 lectores + `base.clj` de `runs/subagents/2026-11-16-lectores-desk/readers/` montados en `<tmp>/kimun/`. El directorio temporal fue eliminado automaticamente al finalizar (`finally: shutil.rmtree(tmp_dir)`).

## Integridad de `SLDB_1` (solo lectura)

- `git -C /mnt/ssd/proyectos/SLDB_1/deskops status --short` antes de la corrida: 285 lineas.
- `git -C /mnt/ssd/proyectos/SLDB_1/deskops status --short` despues de la corrida: 285 lineas (`diff -u` vacio, `STATUS_IDENTICAL=true`).
- No quedaron directorios temporales en `/tmp/kimun-deskops-cmp-*`.

## Metodo de extraccion

- **Lado Kimun**: `flock /tmp/kimun-bb.lock env KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 ./bin/kimun declare read --format json` ejecutado dentro de la copia temporal con git inicializado y `.sldb/` ignorado por `.gitignore`. Se extraen las proposiciones de `desk.tasks` (`desk/tasks/**/task-*.md`: relaciones `desk.base/isa` hacia `Task`, `desk.base/depends-on` y `desk.base/at-node`), normalizando referencias con `normalize_ref` (equivalente a `ref-id` en `readers/base.clj`).
- **Lado SLDB**: ejecucion en solo lectura sobre la copia temporal mediante `/mnt/ssd/proyectos/SLDB_1/.venv/bin/python`, consultando `sldb.api.select_documents(store_dir, {"model": "TaskDoc", "include_linked": False})` y extrayendo el payload de cada archivo con `sldb.runtime.validation.extract_model_data` y su clase de modelo registrada (`TaskCodeDoc`, `TaskDebugDoc`, `TaskDecisionDoc`, `TaskDocsDoc`, `TaskExternalDoc`), normalizando `id`, `depends_on` y `current_node` con `normalize_ref`.

## Conteos (`counts.json`)

| Metrica | Valor | Explicacion |
|---|---:|---|
| `total_union` | 52 | Union de rutas `desk/tasks/**/task-*.md` vistas por Kimun y/o SLDB. |
| `kimun_total` | 52 | Tareas extraidas desde `read-propositions` por `kimun/tasks.clj`. |
| `sldb_total` | 52 | Documentos de la familia `TaskDoc` en el store `.sldb` y modelos de `deskops`. |
| `blank_frontmatter_total` | 0 | Archivos `task-*.md` con al menos una linea en blanco dentro del bloque `--- ... ---` (limite de `cst.cljc` `frontmatter-end`). |
| `exact_matches` | 52 | Tareas presentes en ambos lados con `id`, conjunto normalizado de `depends_on` y `current_node` identicos. |
| `missing_in_kimun` | 0 | Tareas presentes en SLDB y ausentes en Kimun (`blank_frontmatter`: 0, `other`: 0). |
| `missing_in_sldb` | 0 | Tareas presentes en Kimun y ausentes en SLDB (`blank_frontmatter`: 0, `other`: 0). |
| `field_mismatches` | 0 | Tareas presentes en ambos lados con alguna diferencia de campos (`blank_frontmatter`: 0, `other`: 0). |
| `field_mismatch_by_field` | `id: 0, depends_on: 0, current_node: 0` | Ninguno de los tres campos comparados difiere entre Kimun y SLDB. |
| `total_discrepancies` | 0 | Suma de faltantes y diferencias de campos (`blank_frontmatter`: 0, `other`: 0). |
| `kimun_reading_errors` | 0 | Errores en `reading-errors` para rutas `desk/tasks/**/task-*.md`. |

### Desglose por modelo en SLDB (`sldb_by_model`)

- `TaskCodeDoc`: 38
- `TaskDecisionDoc`: 8
- `TaskDocsDoc`: 3
- `TaskDebugDoc`: 2
- `TaskExternalDoc`: 1
- **Total familia `TaskDoc`**: 52

### Resumen de `kimun declare read` (`kimun_declare_read_summary`)

- `files`: 14 (`base.clj` + 13 lectores)
- `relations`: 58
- `propositions`: 0
- `readings`: 13
- `read-propositions`: 12720 (para todo el desk copiado; 309 proposiciones emitidas por `desk.tasks` sobre las 52 tareas)
- `reading-errors`: 0

### Distribucion observada en las 52 tareas

- `current_node`: 51 en `ritual-execution`, 1 en `ritual-closeout`.
- `depends_on`: 10 tareas con dependencias declaradas, 42 con lista vacia; todas coinciden entre `tasks.clj` y `extract_model_data`.

## Discrepancias (`diff.json`)

- **0 discrepancias** (`missing_in_kimun`: `[]`, `missing_in_sldb`: `[]`, `field_mismatches`: `[]`, `kimun_reading_errors`: `[]`, `blank_frontmatter_paths`: `[]`).
- A diferencia de los 44 `ReviewDoc` con escalares multilinea reportados en `runs/subagents/2026-11-16-lectores-desk/REPORT.md`, ninguno de los 52 archivos `desk/tasks/**/task-*.md` contiene lineas en blanco dentro de su frontmatter YAML, por lo que `cst.cljc` (`frontmatter-end`) los reconoce integramente sin necesidad de parser de respaldo.

## Validaciones

- `python3 -m unittest discover -s tests -p 'test_*.py' -v`: 14 tests OK (0 fallos).
- `bb lint`: `rings and docstrings ok: 111 files`.
- `bb oracle`: `9 rows, 0 mismatches`.
- `./bin/kimun include check --format text`: `ok: true`, todos los conteos de findings en 0.
