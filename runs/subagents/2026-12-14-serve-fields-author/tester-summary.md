# python wrapper: `fields`, `author_document`, `types_check`, `stores_health` (2026-12-14)

## Hecho

- `python/kimun/serve.py`: `fields(doc, path=…)`, `author_document(path)`, `types_check()`,
  `stores_health()`, con las query de sus rutas (`routes.cljc:279-284`, `:488-490`).
- `python/tests/test_serve.py`: ruta y query exactas de las 5 llamadas (`%2F` en la ruta).
- `python/tests/test_surface.py`: métodos del cliente ampliados.
- `docs/v2/18` §6: fila `kimun.serve` actualizada.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **74 passed, 12 skipped**.
- Contra `bin/kimun serve --port 18434` real en /tmp/kgtest:
  `types_check` `{checked, invalid, ok?, results}`; `stores_health` `{loose, missing, moved, status}`;
  `author_document docs/note.md` `{backend, root, summary, value}`;
  `fields docs/note.md` → `KimunError` `docs/missing` «no projection linked to document» (la ruta
  contesta su propio error y el cliente lo propaga con su tipo).
- `bb lint` → 166 files ok, versions ok.
