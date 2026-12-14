# `principios.md` decía que el store viejo «vive» en `kimun.legacy`

Corte del 2026-12-14. `docs/v2/principios.md` (los ocho principios, por encima de
`00-nucleo.md`) cerraba el repaso de Acción diciendo «el store viejo vive en `kimun.legacy`,
en cuarentena». `kimun.legacy` se retiró el 2026-12-02 (`05-estado.md`). Corregido a «se
retiró el 2026-12-02».

## Validación

- `check.py` + `diff.txt`: `legacy` solo aparece en la frase del retiro y con la fecha
  2026-12-02; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
