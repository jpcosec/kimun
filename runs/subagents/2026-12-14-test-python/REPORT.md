# `tests/test_deskops_compare.py` existía y nadie lo corría

Corte del 2026-12-14. `scripts/deskops_compare.py` (comparador de `TaskDoc` de kimun contra la
extracción de SLDB, corte del 2026-11-25) trae `tests/test_deskops_compare.py` con 14 pruebas
`unittest`, pero `bb test` solo descubre `test/**/*_test.cljc`: ese archivo no se ejecutaba en
ningún gate.

Se agregó `bb test-python` (`python3 -m unittest discover -s tests -p 'test_*.py'`) a `bb.edn`,
la fila en `08 §3` y la línea en el bloque de build/test del README. No se cambió `bb test`: los
tests Python quedan en su propia tarea (el invariante de la suite Clojure no cambia).

## Validación

- `test-python.txt`: 14 pruebas, OK (exit 0).
- `diff.txt`: la tabla de `08 §3` y `bb.edn` coinciden ahora en 10 tareas (la anterior eran 9;
  este corte agrega `test-python`).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
