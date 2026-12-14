# `06` decía «inventario real» de una superficie que ya no existe

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md` se presentaba como el inventario real
de la CLI y citaba `src/kimun/cli/**`, pero el store anterior y sus comandos se retiraron el
2026-12-02 (`05-estado.md`). Seguían documentados como vigentes `stores
init|check|verify|show|update|reconcile|link|unlink|links`, `docs *`, `models *`, `edges *`,
`graph *`, `predicates *`, `corpus *`, `sections *`, `semantic *`, `find *` e `include build`,
y el ejemplo del envelope usaba `stores check`.

## Qué se hizo (sin borrar historia)

- Nota de vigencia después de la entrada: qué se retiró, que §2 y esas secciones de §3 quedan
  como historia hasta reescribirse, y **cuál es la superficie vigente según `kimun --help`**
  (2026-12-14): `eval`, `repl`, `plugins`, `types`, `pkg`, `sparql`, `view`, `stores
  health|sense|changed|seen|heartbeat`, `include check|gitignore|hook`, `extract`, `render`,
  `validate`, `fields`, `declare`, `serve`, `mcp`, `code`.
- La entrada ya no afirma que todo el documento corresponde a `src/kimun/cli/**`: lo vigente
  vive en `src/kimun/face/cli/**`, y kernel/librerías en `src/kimun/{kernel,lib}/**`.
- Referencias a módulos vigentes corregidas (`kimun.face.cli.out|args|errors|commands.stores`),
  y el ejemplo del envelope pasa a `stores health`.
- No se borra ninguna sección: la reescritura completa de `06` queda pendiente y ahora está
  delimitada.

## Validación

- `help.txt`: `kimun --help` de hoy.
- `check_surface.py` + `diff.txt`: los 17 grupos vigentes de la nota aparecen en `--help`; los
  11 retirados (`docs`, `models`, `edges`, `graph`, `predicates`, `corpus`, `sections`,
  `semantic`, `find`, `legacy`, `knowledge`) no; 0 fallos, exit 0.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

La reescritura entera de `06` (quitar las secciones históricas y documentar en detalle la
superficie de hoy) es un corte aparte; esta nota evita que el documento mienta mientras tanto.
