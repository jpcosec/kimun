# python wrapper: `declare.remove` (2026-12-14)

Siguiente hueco verificable de la superficie §6 (`docs/v2/18`): el grupo `declare` del envoltorio
Python tenía `read`/`add`/… pero no `remove`, que el CLI sí expone (`declare remove --to FILE FORM`).

## Hecho

- `python/kimun/declare.py`: `remove(form, to=None, *, project, binary, timeout)` →
  `kimun declare remove --to FILE FORM`; devuelve `data`, y un rechazo del CLI (proyecto que no
  evalúa sin la forma, `cli/usage` sin `--to`) sale como `KimunError` con su `:exit`.
- `python/tests/test_declare.py`: argv exacto + propagación de `cli/usage` (exit 6).
- `python/tests/test_surface.py`: `remove` añadido a la superficie documentada.
- `python/tests/test_real_binary.py`: contra binario real, `remove` saca la forma del archivo.
- `docs/v2/18` §6: fila de `kimun.declare` actualizada (`add(form, to=…)`, `remove(form, to=…)`,
  `members`, `preview`).

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **65 passed, 11 skipped** (7.2 s).
- `KIMUN_BIN=bin/kimun … pytest python/tests/test_real_binary.py -q` (bajo flock, pod) → **8 passed**.
- `flock /tmp/kimun-bb.lock bb lint` → rings and docstrings ok: 166 files, 27 packages; versions ok.
