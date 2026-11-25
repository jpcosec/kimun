## REFORMULACION

Propósito: producir un corte verificable de la concordancia TaskDoc–SLDB. Resultado: `scripts/deskops_compare.py` modular, `tests/test_deskops_compare.py` y artefactos `runs/subagents/2026-11-25-comparar-taskdoc/{counts.json,diff.json,REPORT.md}`, comparando `id`, `depends_on` y `current_node` normalizados por `ref_id` sobre `desk/tasks/**/task-*.md`. Repos: kimun (escritura en scripts/tests/runs); SLDB_1 solo lectura mediante copia temporal. Límites: sin deskops en `src/kimun/`, nunca escribir en `SLDB_1`, borrar el temp exacto, invocar kimun con `flock` y `memcap 3`. Nodo ejecutable (`task.code`), no agregado.

## AMBIGUEDADES

1. «usando los 13 lectores de `runs/subagents/2026-11-16-lectores-desk/readers/`»: sin interfaz ni forma de invocación; obligaría a inventar el contrato de cada lector.
2. «la extraccion/store de SLDB»: no se especifica cuál fuente ni su formato; obligaría a inventar el origen de verdad.
3. «`depends_on` (conjunto normalizado con `ref_id`)» y «`current_node` (normalizado con `ref_id`)»: faltan regla de normalización y derivación de `ref_id`; obligaría a inventar la semántica de comparación.
4. «clasificando por separado cualquier archivo cuyo frontmatter contenga lineas en blanco»: no aclara si se excluye o solo se etiqueta; obligaría a inventar el criterio.
5. «`flock /tmp/kimun-bb.lock` + `memcap 3`»: `memcap` y alcance del lock no descritos; obligaría a inventar su invocación.
6. «bb lint, bb oracle y bin/kimun include check limpios»: comandos y umbral de "limpio" indefinidos; obligaría a inventar la validación.

## DRY-RUN

Lecturas: TaskDoc, `bin/kimun` del repo kimun, `desk/tasks/**/task-*.md`, los 13 lectores, copia `mktemp` del desk de SLDB. Cambios previstos: crear script y tests; ejecutar el CLI sobre la copia y escribir `counts.json`, `diff.json`, `REPORT.md`; borrar el temp. Dependencias: lectores presentes con interfaz conocida, `bin/kimun declare read --format json` funcional, `flock`/`memcap`/`mktemp` disponibles. Validaciones futuras: `python3 -m unittest discover -s tests -p 'test_*.py'` sin fallos, re-ejecución sobre copia temporal, `git -C /mnt/ssd/proyectos/SLDB_1/deskops status` intacto, `bb lint`, `bb oracle`, `bin/kimun include check`. Nada se ejecuta en esta revisión.

## FUTURO

Un humano debe fijar la interfaz de los 13 lectores y cuál es la fuente "extraccion/store". Otro nodo de tooling debe confirmar los comandos `bb`/`include check` y la disponibilidad de `memcap`. No hay hijos: el nodo es ejecutable.
