# Tanda lista para commit: inventario y explicación de los 90 `repairable` de `kimun doctor`

Sin cambios de código. Verificación del estado exacto del árbol para que el commit del
coordinador no arrastre nada que no deba.

## `kimun doctor` en este repo: 90 `repairable`, 0 errores, `ok: true`

Las 90 son **anclas propias sobre `python/kimun/*.py`**: 76 `anchors/loose` y 14
`anchors/moved`. No son un defecto ni un resto viejo: los `(reading (files "**/*.py") …)` del
paquete `code/symbols` leen todo `.py` del proyecto, así que el envoltorio que escribí hoy
produjo **432 anclas**, y como sus archivos cambiaron después del puntero `.kimun/seen.edn`,
noventa quedan `:moved`/`:loose`.

Se asientan cuando (a) esos archivos se commiteen y (b) se mueva el puntero
(`kimun stores seen --set HEAD`, que es lo que el propio hallazgo propone como `repair`). No los
toco ahora porque mover el puntero antes del commit declararía «mirado hasta HEAD» sobre ediciones
que aún no están en HEAD.

## Inventario de la tanda

**39 archivos rastreados modificados**: 16 seeds de `desk/lifecycle` (retirados por la migración
al paquete actual), `python/` (3 módulos + 2 tests + README), `.github/workflows/{ci,release}`,
`docs/v2/{05,06,12,18}`, `README.md`, `src/kimun/{face/errors,ops/plugins,ops/vocab,lib/session/engine,face/cli/commands/include,face/cli/main}*`,
sus tests, y el estado del desk (`Board.md`, `.sldb/store.yaml`, una tarea del drawer).

**40 sin rastrear**: el seed nuevo `desk/lifecycle/rule-closeout-implicit-code.md`, el registro
`desk/retirements.jsonl`, la tarea `task-doc-truth-pass-06-…` (draft), **4 tests nuevos**
(`include_hook_test.cljc`, `errors_exit_test.cljc`, `test_include_and_packages.py`,
`test_models.py`), 29 directorios de evidencia en `runs/subagents/2026-12-1[34]-*`, y dos
directorios ajenos (`docs/research/`, `runs/research/2026-10-13/`) que no se tocan.

Comprobado que no hay nada que no deba entrar: ni `.venv`, ni `__pycache__`, ni `.pyc`, ni
`index.sqlite`, ni rutas de `/tmp`.

## Verde al momento de este inventario (head `388a739e`)

`bb test` 836/7991/0/0 · `bb lint` 166 files · `bb oracle` 14/0 · `deskops doctor` 2 alertas y 0
errores · `include check` limpio · python 63/10 y 73/0.

Log: `validation.log`.
