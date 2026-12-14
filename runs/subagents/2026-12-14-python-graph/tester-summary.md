# python wrapper: `kimun.graph` (2026-12-14)

Siguiente hueco de superficie del envoltorio Python: el grupo `graph` del CLI (once
subcomandos, `docs/v2/06`) no tenía módulo propio.

## Hecho

- `python/kimun/graph.py`: `data`, `cycles`, `node`, `edges_from`, `edges_to`, `neighbors`,
  `descendants`, `parent`, `roots`, `find`, `export`; cada uno construye su argv y devuelve
  `data`; el error de uso del CLI sale como `KimunError` con su `:exit`.
- `python/kimun/__init__.py`: exporta `graph`.
- `python/tests/test_graph.py` (argv de cada subcomando + error), `test_surface.py` (nombres),
  `test_real_binary.py` (`graph data` y `graph find` sobre el fixture real).
- `docs/v2/18` §6: módulo en la lista y fila `kimun.graph`.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **70 passed, 12 skipped**.
- `KIMUN_BIN=bin/kimun … pytest python/tests/test_real_binary.py -q` (flock, pod) → **9 passed**.
- `bb lint` → 166 files ok, versions ok.
