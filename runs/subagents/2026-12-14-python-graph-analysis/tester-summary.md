# python wrapper: `path`/`order`/`components`/`similar` en `kimun.graph` y `serve` (2026-12-14)

Los cuatro subcomandos que robocop añadió (`ac003a17`, `a2b2ed94`: CLI + HTTP + MCP) ya estaban
en `docs/v2/18 §6` y en `test_surface.SURFACE["graph"]`, pero no en el envoltorio.

## Hecho

- `python/kimun/graph.py`: `path(from_, to, relation=…, directed=False)`, `order(project,
  relation=…)`, `components(project, relation=…)`, `similar(node_id, relation=…, limit=…)`.
- `python/kimun/serve.py`: `graph_path`, `graph_order`, `graph_components`, `graph_similar`
  (`?from&to&relation&directed=true`, `?relation`, `?node&relation&limit`).
- `python/tests/test_graph.py`: argv de los cuatro + `graph/cycle` (exit 3) propagado.
- `python/tests/test_serve.py`: query exacta de las 8 llamadas; `test_surface.py` ya listaba los
  nombres (sin cambios).
- `docs/v2/18` §6: `kimun.serve` con los cuatro métodos nuevos.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **78 passed, 12 skipped**.
- Contra `bin/kimun` real en /tmp/kgtest: `path a/b c/d` → `['a/b','c/d']` len 1; `--directed`
  inverso `None`; `order` `['c/d','f/g','a/b','d/e']`; `components` `[['a/b','c/d'],['d/e','f/g']]`,
  `isolated []`; `similar` `[]`.
- Contra `bin/kimun serve --port 18437`: los cuatro dan lo mismo que el CLI.
- `bb lint` → 166 files ok, versions ok.
