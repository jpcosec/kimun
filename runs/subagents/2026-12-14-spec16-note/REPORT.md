# `16` (spec 16) no decía que el pool se retiró ni dónde vive hoy lo implementado

Corte del 2026-12-14. `docs/v2/16-modelos-como-subgrafos.md` presentaba la spec M1 con su
implementación en `kimun.surface.models.subgraph` y «resto de M1 pendiente» sobre el árbol
`models` del pool, retirado con el store el 2026-12-02. Se agregó una nota de cabecera: el pool
se retiró; los descriptores/selectores viven en `kimun.lib.models.*`; el modelo de documento
vigente es `(def-projection …)` con forma SHACL (`17 §5`); y lo que sigue en pie de M1 está en
`lib.models.{subgraph,selector,selector-cst,capture,projection}`.

## Validación

- `check_note.py` + `diff.txt`: nota, fecha, `kimun.lib.models`, `def-projection` y remisión a
  `17 §5` presentes; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
