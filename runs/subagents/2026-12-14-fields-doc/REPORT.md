# La sección `fields` de `06` describía ocho subcomandos; hay dos (con alias)

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §3 fields` listaba `get`, `schema`,
`query`, `set`, `unset`, `append`, `clean` y `clear`, y decía que `DOC` era «nombre, tree-id o
`Model:doc`». El grupo vigente (`src/kimun/face/cli/commands/fields.cljc`) solo tiene
`get`/`show` y `set`/`create`/`update`; `DOC` es la ruta relativa de un documento con
`(def-projection …)` y la sesión se abre en memoria (solo lectura para `get`); no hay store.

Se reescribió la sección con los dos subcomandos, sus alias y las claves de la data de `get`.

## Validación

- `check_fields_docs.py` + `diff.txt`: los 5 nombres del mapa `commands` (get, show, set,
  create, update) aparecen en la sección; 0 faltantes (exit 0).
- `directed.txt`: `kimun.face.cli.fields-test`, 2 pruebas, 24 aserciones, 0 fallos (cubre
  `get`/`set` y los alias `show`/`update` sobre proyecciones).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
