# El mapeo sldb v1 → kimun de `06 §5` era de la CLI retirada

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §5` mapeaba sldb v1 a la CLI v2 de la
era del store (`stores init`, `docs *`, `models *`, `edges *`, `graph *`, `predicates *`,
`find`, `include build`…) como si fuera la de hoy. Se movió al archivo de la CLI retirada
(`docs/archive/v2/06-cli-retirada-2026-10-09.md`, con su cabecera «Mapeo sldb v1 → kimun
(2026-10-09)») y §5 queda como una remisión que conserva el número (lo citan las filas
`RS1`/`RS2`/`C2` de `12`).

## Validación

- `check_mapping.py` + `diff.txt`: `06 §5` ya no tiene la tabla y remite al archivo; el archivo
  tiene la tabla; 0 fallos.
- `checkers.txt`: los 8 checkers de los cortes anteriores siguen en 0 (mcp 21/21, declare 8/8,
  serve 25/25, fields 5/5, include, stores, kernel 16/16, vigencia 10 retirados/8 vigentes).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
