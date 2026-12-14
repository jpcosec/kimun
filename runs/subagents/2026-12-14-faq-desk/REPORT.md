# La FAQ decía que el desk es un store de kimun y que no se usa deskops

Corte del 2026-12-14. `docs/faq.md` cerraba con «The desk is a kimun store at `.kimun/`,
built by `bin/kimun include build` (alias `bb desk`) … the deskops CLI is not used in this
repository». Contradice la dirección del owner (2026-11-16: el desk es un deskops desk) y
`AGENTS.md` (`deskops doctor` debe estar sano); además `include build`/`bb desk` no existen
desde el 2026-12-02. También decía que solo estaban «las superficies base S/M» y contaba el
manifiesto Wittgenstein con cifras que pueden cambiar.

Se corrigió: el desk es un **deskops desk** (`desk/` versionado, kimun el producto no depende de
él; tareas y artefactos solo con el CLI `deskops`, `deskops doctor` sano), el mecanismo viejo
del store `.kimun/` está retirado (2026-12-02, ver `13-include.md`), y la sección de qué hay
hoy remite a `05 §1` y `06` en vez de repetir recuentos del manifiesto.

## Validación

- `check_faq.py` + `diff.txt`: la FAQ ya no menciona `include build`, `bb desk` ni «not used in
  this repository», y sí `deskops desk`, `deskops` CLI y `deskops doctor`; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
- Evidencia de que el desk es de deskops: `deskops doctor` → «Desk is healthy».
