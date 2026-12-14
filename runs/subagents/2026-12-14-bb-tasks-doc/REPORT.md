# `08-distribucion` listaba tareas de `bb` que ya no existen y omitía las nuevas

Corte del 2026-12-14. `docs/v2/08-distribucion.md §3` documentaba `bb store-size` y `bb desk`
(ninguna existe: `scripts/store_size.clj` se borró y `include build` también) y no tenía
`bb semantic-env` ni `bb lean`; `bb cli`/`bb jar` citaban `kimun.cli.main` (hoy
`kimun.face.cli.main`). §5 no mostraba la clave `:pods` de `release.edn` ni explicaba que su
`:sha256` es `nil` hasta publicar un pod de CI. §0 decía «store `.kimun/`» para el binario.

Corregido: la tabla de tareas coincide con `bb.edn` (9 tareas), el ejemplo de `release.edn`
lleva `:pods` con su nota, y §0 habla del puntero `.kimun/seen.edn` como único estado local.

## Validación

- `check_bb_tasks.py` + `diff.txt`: 9 tareas en `bb.edn` = 9 filas en §3, sin sobrantes ni
  faltantes (exit 0).
- `check_release_doc.py` + `release-diff.txt`: las 5 claves (`version`, `bb`, `platforms`,
  `sha256`, `pods`) están en `release.edn` y en §5 (exit 0).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
