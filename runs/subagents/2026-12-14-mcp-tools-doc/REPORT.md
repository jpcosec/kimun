# La tabla de herramientas MCP de `06` estaba en 11 de 21

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md` §`mcp` documenta las herramientas como
una tabla de 11 filas, y el servidor (`src/kimun/face/mcp.cljc`) tiene 21: faltaban
`declare_preview`, `code_catalog`, `code_eval`, `eval`, `eval_write`, `sexpr_catalog`,
`plugins_list`, `types_list`, `types_check` y `types_compact`. Además:

- la fila de `kimun_declare_about` no decía que acepta `proposition` (el esquema y la CLI sí);
- el texto nombraba `kimun.surface.mcp/tools` y `kimun.cli.main/run`, módulos de antes del
  renombre (hoy `kimun.face.mcp/tools` y `kimun.face.cli.main/run`);
- el párrafo del protocolo no decía qué pasa con `ping`, las notificaciones, un método
  desconocido (`-32601`) ni unos `params` inválidos (`-32602`), que el servidor ya hace.

Todo corregido. No se cambió código.

## Validación

- `check_mcp_tools.py` + `diff.txt`: la tabla tiene 21 filas y el servidor 21 herramientas, sin
  nombres de más ni de menos (exit 0). El script compara los `:name` de
  `kimun.face.mcp/tools` con las filas de la tabla.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

`docs/v2/drafts/plan-producto.md` sigue diciendo «nueve herramientas» en la sección «Avance al
2026-11-16»: es el número de esa fecha y la sección es histórica, así que no se toca.
