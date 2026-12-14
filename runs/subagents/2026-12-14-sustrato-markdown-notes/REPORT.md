# `02` y `04` seguían presentándose como vigentes sin decir qué cambió

Corte del 2026-12-14. `docs/v2/02-sustrato-computacional.md` fija el contrato del store y sus
revisiones, y `04-superficie-markdown.md` habla del «pool» y de `kimun.surface.markdown.*`.
El store se retiró el 2026-12-02 y el parser es solo tree-sitter desde la decisión 13
(2026-12-01).

Se agregó a cada uno una nota de vigencia en la cabecera: en `02`, que el store y el «rehacer
git» son historia y que lo válido (proposiciones, canon, grafo) vive en `00-nucleo.md`,
`14 §21` y `17`; en `04`, que el perfil y el AST siguen, que el parser es solo el pod y que las
lenguas están en `kimun.lib.markdown.*` (el «pool» retirado). No se borra texto; la medición de
`04 §11.2` se conserva como evidencia.

## Validación

- `check_notes.py` + `diff.txt`: ambos tienen la nota, la fecha 2026-12-02 y la remisión
  (`00-nucleo.md` / `kimun.lib.markdown`); 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
