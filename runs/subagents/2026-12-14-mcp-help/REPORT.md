# El `--help` de `mcp` decía que servía solo los comandos read de declare y stores

Corte del 2026-12-14. `src/kimun/face/cli/main.cljc` (línea del grupo `mcp` en `--help`) decía
«the declare and stores read commands as tools». El servidor tiene 21 herramientas, incluidas
`code catalog|eval`, `eval`/`eval_write`, `sexpr_catalog`, `plugins list` y
`types list|check|compact` (ver `06 §mcp`). Corregida la línea del help.

## Validación

- `help-line.txt`: la línea de `kimun --help` ya nombra declare, stores, code, eval, plugins y
  types.
- `directed.txt`: `kimun.face.cli.main-test`, 7 pruebas, 42 aserciones, 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
