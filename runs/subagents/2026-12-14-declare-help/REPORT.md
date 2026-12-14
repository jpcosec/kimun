# El `--help` no mostraba todas las opciones que la CLI acepta

Corte del 2026-12-14. `bin/kimun --help` es la lista de la superficie (README). Faltaban:

- en `declare add`: `--by`, `--entry` (autor de la forma);
- en `declare about`: `--proposition ID`;
- en `pkg new`: `--dir`, `--prefix`, `--iri`, `--quarantine`, `--retire-when`, `--overwrite`;
- en `vocab compile`: `--author`, `--url`, `--rdf-format`;
- las formas largas `--output` (extract/render) y `--file` (sparql).

Se agregaron todas a sus líneas.

## Validación

- `all_options.py` + `help-options.txt`: recorre los `spec` de `commands/*.cljc`,
  `ops/plugins.cljc` y `main.cljc` (52 opciones) y no falta ninguna en `--help`.
- `check_help_options.py` + `diff.txt`: las opciones de `declare` y `pkg` (14) están.
- `directed.txt`: `kimun.face.cli.main-test`, 7 pruebas, 42 aserciones, 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
