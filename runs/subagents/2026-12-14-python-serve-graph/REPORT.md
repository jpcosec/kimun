# El cliente HTTP Python no tenía las cuatro rutas nuevas de `graph`

Corte del 2026-12-14, sobre `be2ab8df`. `python/kimun/serve.py` cubría las once rutas
`/api/graph/*` originales; las cuatro que agregué a HTTP (`/api/graph/{path,order,components,
similar}`) no estaban en el `Client`. Se añadieron:

- `graph_path(from, to, relation=…, directed=…)`
- `graph_order(relation=…)`
- `graph_components(relation=…)`
- `graph_similar(id, relation=…, limit=…)`

con sus pruebas en `test_serve.py` (ruta, query y `directed=true`), en `test_surface.py` y la
fila `kimun.serve` de `18 §6`.

## Validación

- `pytest.txt`: `KIMUN_BIN=bin/kimun python -m pytest python/tests -q` → **84 passed, 3
  skipped**.
- `serve.txt`: contra `bin/kimun serve` real en un proyecto temporal:
  `graph_path → ['a/b','c/d']`, `graph_order → [['c/d'], ['a/b']]`,
  `graph_components → [['a/b','c/d']]`, `graph_similar → []`.
