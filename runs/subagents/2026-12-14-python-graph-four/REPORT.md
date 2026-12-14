# El envoltorio Python `kimun.graph` no tenía los cuatro subcomandos nuevos

Corte del 2026-12-14, sobre `44a3b4ee`. `python/kimun/graph.py` cubría los once subcomandos
originales; tras `ac003a17`/`a2b2ed94` el CLI tiene además `path`, `order`, `components` y
`similar` (y sus caras HTTP/MCP). Se agregaron al módulo:

- `path(from, to, project=None, relation=None, directed=False)`
- `order(project=None, relation=None)`
- `components(project=None, relation=None)`
- `similar(id, project=None, relation=None, limit=None)`

y sus pruebas de argv (`test_graph.py`), de superficie (`test_surface.py`), contra el binario
real (`test_real_binary.py`: path, order, components, similar sobre el proyecto de prueba) y la
fila `kimun.graph` de `18 §6` (quince subcomandos).

## Validación

- `pytest.txt`: `KIMUN_BIN=bin/kimun python -m pytest python/tests -q` → **84 passed, 3
  skipped** (antes 83 passed; la prueba real nueva pasa contra `bin/kimun`).
