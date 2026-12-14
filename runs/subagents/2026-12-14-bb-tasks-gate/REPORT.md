# `08 §3` no listaba tres tareas de `bb.edn`; ahora un test lo vigila

Corte del 2026-12-14. La tabla de tareas de `docs/v2/08-distribucion.md §3` quedó en 10 filas
(corte del 2026-12-14 sobre `main`) y `bb.edn` declara 13: faltaban `versions`, `budget` y
`coverage`. La nota de `test-python` lo había comprobado con un script suelto de `runs/`, que
nadie vuelve a correr.

## Hecho

- `docs/v2/08-distribucion.md §3`: filas para `bb versions check|sync|outdated`, `bb budget` y
  `bb coverage`, con lo que hace cada una según `bb.edn`; la fila de `test-python` nombra el gate
  nuevo.
- `tests/test_bb_tasks.py` (nuevo, corre en `bb test-python`): exige que la tabla de §3 liste
  exactamente los tasks de `bb.edn` (nombres y filas) y que cada fila diga qué hace (>20 car.).
  Comprobado que falla quitando una fila (`bb budget`) y vuelve a verde al restaurarla.

## Validación (salida real)

- `bb versions check`: `versions ok: every manifest matches versions.edn`.
- `bb coverage`: tabla por anillo (p. ej. `ops 19/23 (82.6%)`) y lista de namespaces sin cubrir.
- `bb budget`: JSON con tiempos (`resident_warm: 0.17`).
- `bb test-python`: Ran 29 tests, OK (27 + los 2 nuevos).
- `python3 -m unittest tests.test_bb_tasks`: 2 tests, OK; con una fila renombrada falla con
  `bb.edn and docs/v2/08-distribucion.md §3 disagree: add or drop the row`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.

Queda a la vista que `bb coverage` informa 19 namespaces sin cubrir (p. ej.
`kimun.ops.declare`, `kimun.face.cli.commands.*`): es el siguiente tema, no una regresión.
