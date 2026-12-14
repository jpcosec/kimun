# Las secciones retiradas de `06` se archivan; el documento queda de la CLI vigente

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md` conservaba, como si fueran superficie,
el store `.kimun/` formato 4 y los grupos `docs`, `models`, `find`, `corpus`, `rebuild-indexes`,
`edges`, `predicates`, `graph`, `sections` y `semantic`, retirados el 2026-12-02. Se movieron
**verbatim** a `docs/archive/v2/06-cli-retirada-2026-10-09.md` (137 líneas, con su cabecera) y
en `06`:

- §2 queda como una línea que dice que el store está retirado y remite al archivo;
- §3 conserva solo las secciones vigentes (kernel y plugins, stores —con la nota de filas
  históricas—, include, extract/render/validate, fields, declare, serve, mcp, recorrido);
- la nota de vigencia y `docs/v2/README.md` apuntan al archivo;
- §6 «No implementado» se reescribió: ya no afirma que no existe `eval` (existe) y deja lo que
  de verdad falta (evaluador anclado S4/S5, `C2`, capa G/embeddings, host Node);
- la referencia del heartbeat a `kimun.surface.heartbeat` (namespace inexistente) pasa a
  `kimun.face.cli.commands.stores/heartbeat`.

## Validación

- `check_vigencia.py` + `diff.txt`: los 10 grupos retirados ya no están en `06` y sí en el
  archivo; las 8 secciones vigentes siguen; el formato 4 no está en `06` y sí en el archivo.
- `checkers.txt`: los siete checkers de los cortes anteriores (mcp 21/21, declare 8/8, serve
  25/25, fields 5/5, include, stores, kernel 14/14) siguen en 0 diferencias tras el recorte.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

El archivo conserva el texto tal como estaba (incluidas sus referencias a módulos de la época);
§5 sigue siendo el mapeo histórico sldb v1 → kimun y no se toca.
