# Test que vigila las rutas de docs vivos tras Polylith

Corte del 2026-12-14. Las rutas de docs vivos se actualizaron en `fb342463` y `039efc4e`;
este test las vuelve un gate (`bb test-python`) para que no reaparezcan citas a rutas
inexistentes:

- `tests/test_docs_paths.py`:
  - toda ruta entre backticks `components/...` o `bases/...` en `docs/v2/**/*.md`
    (salvo `drafts/` y `archive/`) debe existir;
  - los docs vivos fuera de `19-polylith.md` (que documenta el antiguo layout) no deben
    citar rutas retiradas `src/kimun/...`.

## Validación

- `python3 -m unittest tests.test_docs_paths -v` → 2 tests, OK.
- `flock … bb test-python` → **31 tests, OK (5 skipped)**.
