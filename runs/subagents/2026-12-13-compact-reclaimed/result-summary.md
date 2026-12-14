# `--compact`: `:reclaimed` queda con invariante y con su signo documentado

No commit. Archivos: `src/kimun/lib/session/engine.cljc` (docstring), `test/kimun/ops/doctor_test.cljc`
(dos aserciones). Sin cambio de comportamiento.

## El hueco

`compact-dir!` devuelve `:reclaimed (- bytes-before bytes-after)`, y en un store diminuto ese
número es **negativo** (el rebuilding v3 escribe un layout mayor que el que reemplaza: 81920 →
86016, `-4096`). El test que existía (`doctor-compact-rebuilds-datalevin-store-v3`) miraba
`compacted?`, `bytes-before` y `bytes-after`, **nunca `reclaimed`** — la única señal útil para
decidir si valía la pena compactar no tenía guardián ni docstring.

## El cambio

- `compact-dir!` documenta las dos formas de respuesta y dice, con el caso medido, que
  `:reclaimed` puede ser negativo: «a caller that wants to know whether to bother should read
  the number, not `:compacted?`».
- El test fija el invariante `reclaimed = bytes-before - bytes-after`, que es lo que hace que
  el número signifique algo, y que sea entero.

## Validación

| check | result |
|---|---|
| `bb test kimun.ops.doctor-test` | 12 tests, 57 assertions, 0 failures |
| `compact-dir!` en vivo | `:compacted? true`, `:reclaimed 0`, `matches 0` |
| `bb lint` | rings and docstrings ok: 166 files, 27 packages |
| `bb test` (completa) | **828 tests, 7872 assertions, 0 failures, 0 errors**, 140 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |

Sigue abierto para el dueño si `--compact` debe **saltarse** la reconstrucción cuando no baja
el tamaño; eso sí sería comportamiento, y por eso no lo toco.

Log: `validation.log`.
