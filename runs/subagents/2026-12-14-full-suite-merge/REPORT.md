# `05-estado §2` con las cifras del árbol mergeado

Corte del 2026-12-14. La línea **Suite** de `docs/v2/05-estado.md §2` citaba la corrida del
2026-12-14 sobre `main` antes del merge (`446f7d2f`: 723 tests, 6.913 aserciones, 117
namespaces; `bb lint` 136 archivos). El árbol mergeado (merge de `robocop2/main` `84871b76` +
`scripts/deskops_synthetic_desk.py` y lectores al día + `:ids` en lectores) tiene más namespaces
y más pruebas.

## Hecho

- `docs/v2/05-estado.md §2`: la línea **Suite** pasa a la corrida de hoy sobre el árbol del merge
  en `5cd20c7e`: **851 tests, 8.274 aserciones, 140 namespaces, 0 fallos y 0 errores**;
  `bb lint`: **166 archivos y 27 paquetes**; `bb oracle` sin desajustes (14 filas); `include
  check` limpio. Evidencia copiada a `runs/subagents/2026-12-14-full-suite-merge/full-test.txt`.

## Validación (salida real)

- `flock /tmp/kimun-bb.lock env KIMUN_POD=<pod de main> memcap 3 bb test` (suite completa, con la
  release del pod enlazada de forma read-only solo para las dos pruebas de bundle; enlaces
  retirados después): `{:test 851, :pass 8274, :fail 0, :error 0, :namespaces 140}`, exit 0,
  ~9 min; salida íntegra en `full-test.txt`.
- `bb oracle`: `14 rows, 0 mismatches`.
- `bb lint`: `rings and docstrings ok: 166 files, 27 packages`; `versions ok`.
- `bb test kimun.doc14-contract-test`: 4 tests, 176 aserciones, 0 fallos.
