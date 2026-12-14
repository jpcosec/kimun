# python wrapper: `serve.Client` over the eleven `/api/graph*` routes (2026-12-14)

## Hecho

- `python/kimun/serve.py`: `graph_node`, `graph_edges_from`, `graph_edges_to`,
  `graph_neighbors`, `graph_descendants`, `graph_parent`, `graph_roots`, `graph_cycles`,
  `graph_export`, `graph_find` — `GET` a su ruta con los mismos parámetros que las rutas
  (`routes.cljc:290-314`); `graph()` (`/api/graph`) ya existía.
- `python/tests/test_serve.py`: ruta y query exactas de las 14 llamadas (incluye `%2F` en ids).
- `python/tests/test_surface.py`: métodos del cliente ampliados.
- `docs/v2/18` §6: fila `kimun.serve` actualizada.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **71 passed, 12 skipped**.
- Contra `bin/kimun serve --port 18431` real en /tmp/kgtest (flock, pod): `graph_node a/b`,
  `edges-from 1`, `edges-to 1`, `neighbors 1`, `descendants 1`, `parent 1`,
  `roots ['a/b']`, `cycles {}` (sin ciclos), `export` nodos, `find ['a/b']`.
- `bb lint` → 166 files ok, versions ok.
