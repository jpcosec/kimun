# python wrapper: `serve.Client` para el resto de lecturas (2026-12-14)

## Hecho

- `python/kimun/serve.py`: `catalog()` y `db_summary()` (desenvuelven el `value` del sobre
  `eval`), `plugins()`, `models()`, `models_show(name)`, `models_check(name=…)`, `doctor(only=…)`,
  `lint()`, `detector_status()` — las rutas de lectura de `docs/v2/06 §4` que faltaban.
- `python/tests/test_serve.py`: ruta y query exactas de las 11 llamadas.
- `python/tests/test_surface.py`: métodos del cliente ampliados.
- `docs/v2/18` §6: fila `kimun.serve` actualizada.

## Validación

- `PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q`
  → **73 passed, 12 skipped**.
- Contra `bin/kimun serve --port 18433` real en /tmp/kgtest: `catalog` `{repl, sdk}`;
  `db_summary` `{relations 1, propositions 1, types 0, plugins 15, commands 16}`;
  `plugins` `{plugins, root, summary}`; `models` `{count 0, models []}`; `models_check`
  `{exact, files, findings, read}`; `doctor` `{by-severity, findings, ok?, root, summary}`;
  `lint` `{count, problems}`; `detector_status` `{certainty, closed?, …}`.
- `bb lint` → 166 files ok, versions ok.
