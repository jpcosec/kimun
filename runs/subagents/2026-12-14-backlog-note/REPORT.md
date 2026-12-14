# `12-ecosistema-y-pendientes` seguía leyéndose como la cola de trabajo viva

Corte del 2026-12-14. El backlog de `docs/v2/12-ecosistema-y-pendientes.md §1` está lleno de
filas del store retirado (`K1`, `K2a`, `K2b`, `K3`, `K5`, `M1`, `M2`, `RS1`, `RS2`, `C2`) y su
nota vigente era del 2026-11-16. Se agregó una nota 2026-12-14 que dice que el store se retiró
el 2026-12-02, que esas filas son historia, y que lo que falta hoy está en `05-estado.md §1`,
`06 §6` y el drawer de `desk/`; la tabla queda como mapa de dependencias, no como cola viva.

## Validación

- `check_note.py` + `diff.txt`: la nota, la fecha y las tres remisiones están presentes; 0
  fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
