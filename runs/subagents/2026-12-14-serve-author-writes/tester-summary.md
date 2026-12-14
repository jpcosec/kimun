# python wrapper: `author_save` y `author_declare` (2026-12-14)

Últimas dos rutas del `serve` sin método en el cliente: las escrituras de autoría.

## Hecho

- `python/kimun/serve.py`: `author_save(path, blocks=…|content=…)` (`POST /api/author/save`) y
  `author_declare(to, form, context=…)` (`POST /api/author/declare`), con el cuerpo JSON que
  leen `author-save`/`author-declare` (`routes.cljc:167-194`).
- `python/tests/test_serve.py`: cuerpo exacto de las 4 llamadas y cabecera JSON.
- `python/tests/test_surface.py`: métodos del cliente ampliados.
- `docs/v2/18` §6: fila `kimun.serve` actualizada.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **75 passed, 12 skipped**.
- Contra `bin/kimun serve --port 18436` real en /tmp/kgtest: `author_declare kimun/app.clj
  "(depends-on d/e f/g)"` → `{backend, root, summary, value}` y la forma queda en el archivo;
  `author_save docs/note.md content` → `{backend, root, summary, value}`; forma sin cerrar →
  `KimunError declare/syntax` (propagado con su tipo).
- `bb lint` → 166 files ok, versions ok.
