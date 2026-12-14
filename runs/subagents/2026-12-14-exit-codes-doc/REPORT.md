# La tabla de códigos de salida de `06 §1` citaba namespaces que ya no mapean

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §1` reproducía a mano la tabla de
`kimun.face.errors`: le faltaban namespaces que hoy existen (`author`, `code-mode`, `export`,
`git`, `plugins`, `projection`, `ref`, `session`, `types`, `notation`, `view`) y tipos de
`exit-by-type` (`:eval/read-only`, `:path/forbidden`, `:file/not-found`, `:ref/unknown`,
`:view/unknown`, `:notation/unknown`, `:cli/unknown-model`).

La tabla se regeneró desde `src/kimun/face/errors.cljc`: fila por código con los namespaces de
`exit-by-namespace`, los tipos de `exit-by-type` y las reglas por nombre (`*/missing`, `*/empty`,
`*/ambiguous`, `*/conflict`, `*/stale`), más `plan/rejected` con capability (7) y
`path/forbidden` (7).

## Validación

- `check_exit_codes.py` + `diff.txt`: los 29 namespaces de `exit-by-namespace` están en la fila
  de su código y los 19 tipos de `exit-by-type` en la suya; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
