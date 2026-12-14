# El test Python existía pero CI tampoco lo corría

Corte del 2026-12-14. Tras agregar `bb test-python` (corte anterior), se conectó a los dos
workflows: `.github/workflows/ci.yml` lo corre después de `bb test`, y
`.github/workflows/release.yml` en la línea `bb lint && bb test && bb test-python && bb oracle`.
Ambos tienen `actions/setup-python` (3.12), así que no añaden requisito nuevo.

## Validación

- `check_ci.py` + `diff.txt`: los dos YAML parsean y contienen `bb test-python` en un step; 0
  fallos. (El CI de GitHub no se ha ejecutado aquí: sin red.)
- `test-python.txt`: 14 pruebas OK. `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
