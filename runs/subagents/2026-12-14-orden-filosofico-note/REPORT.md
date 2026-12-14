# `01-orden-filosofico` (autoridad nº 1) seguía con el pool y las revisiones como núcleo

Corte del 2026-12-14. `docs/v2/01-orden-filosofico.md` describe el «pool de nodos», las
revisiones inmutables y el log como fuente de verdad (§2 y §4), del store retirado el
2026-12-02. Se agregó una nota de cabecera: esas partes son del store retirado; el núcleo
vigente (proposiciones `(R A B)` en declaraciones `kimun/*.clj`, sin store, realidad en las
fuentes) está en `00-nucleo.md`, `principios.md` y `05-estado.md §1`; identidad y continuidad,
en `14 §21`. La corrección del dueño de 2026-11-14 y las revisiones de 2026-10-09 se conservan.

## Validación

- `check_note.py` + `diff.txt`: nota, fecha de retiro y remisiones presentes; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
