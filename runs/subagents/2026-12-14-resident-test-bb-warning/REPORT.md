# `resident_test`: el aviso de versión de bb no cuenta como ruido del CLI

Corte del 2026-12-14. La suite completa en esta máquina (bb 1.13.219; `bb.edn` pide 1.13.231)
tenía 2 fallos en `resident_test`: los casos que exigen stderr vacío
(`a-resident-that-does-not-list-the-group-is-skipped-without-noise` y
`a-resident-recovers-after-the-project-declarations-are-fixed`) recibían primero la línea
`WARNING: this project requires babashka 1.13.231 or newer, but you have: 1.13.219`, que la emite
babashka y no kimun.

Se añadió `cli-stderr`, que quita solo esa línea del stderr del subproceso antes de comparar.
Cualquier otro stderr sigue fallando la aserción.

## Validación

- `flock … bb test kimun.face.cli.resident-test` → **8 tests, 62 assertions, 0 failures, 0 errors**
  (`test.txt`).
- `bb lint` → ok (`lint.txt`).
