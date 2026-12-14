# La tabla del envoltorio Python en `18 §6` no coincidía con las firmas reales

Corte del 2026-12-14, sobre `bd0442c8`. `docs/v2/18-superficie-para-consumidores.md §6` listaba
`models.extract(model, text)`, `render(model, payload)`, `validate(model, text)`,
`include.plan(project)`, `declare.about(project, term)` y un `serve.Client` con menos métodos
que los reales. Inspeccionando `python/kimun` (`inspect.signature`): `extract(document, model)`,
`render(payload, model=None)`, `validate(document=None, payload=None, model=None, mode=None)`,
`plan(paths, project=None)`, `about(term, project=None, exact=False, path=…)`, y el `Client`
tiene además `types`, `documents`, `query`, `save`, `apply_changes` y `render` por palabras
clave. Corregidas las cuatro filas de la tabla.

## Validación

- `check_wrapper.py` + `diff.txt`: todos los nombres de la tabla existen en
  `python/kimun` y aparecen en §6; `models.extract` e `include.plan` coinciden con su
  `inspect.signature`; 0 fallos.
- `python/tests`: sin cambios de código; 73 passed, 3 skipped con `KIMUN_BIN=bin/kimun` (corte
  anterior).
