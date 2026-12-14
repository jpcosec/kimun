# Python: definiciones duplicadas por el merge de snapshot 4

Corte del 2026-12-14, sobre `b6947417`. El merge `a0aa908c` dejó duplicadas las cuatro
funciones que robocop añadió (`path`, `order`, `components`, `similar`) en `python/kimun/graph.py`,
los cuatro métodos `graph_*` en `python/kimun/serve.py`, la prueba `test_serve.py` de sus rutas
(la de snapshot 4 ya las cubría en `test_the_graph_traversals_use_their_route_and_query`) y
`test_path_order_components_and_similar_build_their_argv` en `test_graph.py` (la definición
posterior tapaba a la primera). Se conserva en cada caso la versión más completa (la de snapshot 4
en `graph.py`/`serve.py`; la primera en las pruebas).

Un barrido AST de `python/kimun/*.py` y `python/tests/test_*.py` no encuentra funciones ni métodos
duplicados.

## Validación

- `pytest python/tests -q` con `KIMUN_BIN=/mnt/ssd/proyectos/kimun/bin/kimun` y `KIMUN_POD`:
  **86 passed, 3 skipped** (`pytest.txt`).
- `bb lint`: ok (ver `lint.txt`).
