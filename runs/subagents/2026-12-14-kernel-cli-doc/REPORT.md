# `06` no documentaba los grupos del núcleo actual

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §3` tenía secciones para los grupos
retirados y para `declare`/`serve`/`mcp`/`fields`, pero **ninguna** para `eval`, `repl`,
`plugins`, `types`, `pkg`, `sparql`, `view` ni `code`, que son la superficie del núcleo de hoy
(`kimun --help`). Se agregó la sección «kernel y plugins» con una fila por comando: opciones y
la forma de `:data` según `ops/plugins.cljc`, `face/cli/commands/{code,pkg,sparql}.cljc` y
`kimun/face/cli/main.cljc`.

## Validación

- `check_kernel_docs.py` + `diff.txt`: los 14 comandos/subcomandos esperados están en la
  sección; 0 faltantes.
- `smoke.txt`: `code eval "(+ 1 2)"` → `result: 3`; `types list` → 2 tipos, 5 bindings;
  `pkg list` → 27 paquetes; `eval "(summary)"` → resumen del grafo. Todos exit 0.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
