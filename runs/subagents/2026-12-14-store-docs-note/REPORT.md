# `10` y `07` seguían vendiéndose como el mecanismo de hoy

Corte del 2026-12-14. `docs/v2/10-escala.md` se declara «único dueño del formato en disco» y
describe los formatos 2/3/4 del store, y `docs/v2/07-modelos-como-nodos.md` decía que «sigue
describiendo lo implementado hoy» sobre el modelo como nodo del pool. El store se retiró el
2026-12-02 (`05-estado.md`).

Se agregó a cada uno una nota de cabecera que dice que es documento histórico, la fecha del
retiro y dónde está lo vigente: para `10`, git (`stores changed|sense|health`) y las
proposiciones/proyecciones (`00`, `17`); para `07`, `(def-projection …)` con forma SHACL
(`lib.models`, `17 §5`). No se borra texto.

## Validación

- `check_notes.py` + `diff.txt`: los dos documentos tienen la nota, la fecha 2026-12-02 y la
  remisión a `05-estado.md`; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
