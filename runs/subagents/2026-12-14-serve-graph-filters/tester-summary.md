# python wrapper: `serve.Client.graph()` con los filtros de `/api/graph` (2026-12-14)

## Hecho

- `python/kimun/serve.py`: `graph(relation=…, kind=…, limit=…)` manda la query que `api-graph`
  ya lee (`routes.cljc:145-157`); sin argumentos la URL sigue siendo `/api/graph`.
- `python/tests/test_serve.py`: sin filtros `/api/graph`, con filtros
  `/api/graph?relation=app%2Fdepends-on&kind=term&limit=5`.
- `docs/v2/18` §6: fila `kimun.serve` con `graph(relation=…, kind=…, limit=…)`.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **72 passed, 12 skipped**.
- Contra `bin/kimun serve --port 18432` real en /tmp/kgtest: `graph()` 2 nodos/1 arista;
  `relation=app/depends-on` 1 arista; `kind=term` 2 nodos; `limit=1` 2 nodos; `kind=document` 0.
- `bb lint` → 166 files ok, versions ok.
