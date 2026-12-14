# `kimun.ops.include` sin tests directos

Corte del 2026-12-14. `bb coverage` (nuevo en `08 §3`) marcaba 19 namespaces sin cubrir; uno de
ellos es `kimun.ops.include` (el `kimun include` solo se probaba a través de la CLI, así que el
análisis de cobertura —que mide require directo o transitivo desde los tests— no lo veía).

## Hecho

- `test/kimun/ops/include_test.cljc` (nuevo, 5 tests, 28 aserciones): `repo-root`, `git-tracked`,
  `git-staged`; errores `:include/invalid` fuera de git y `:include/missing` sin
  `kimun.include.edn`; `config-plan` (cfg, files, plan de modelos y documentos);
  `managed-block` y `merge-block` (añade a un `.gitignore` con contenido, idempotente al repetir,
  y sustituye el bloque en su sitio); `drift` (limpio; `tracked-undeclared` al borrar del árbol un
  documento rastreado; `declared-not-tracked` con un documento nuevo sin `git add`;
  `store-tracked` con `.kimun/seen.edn` forzado al índice; y `staged?` comparando solo lo staged)
  y `findings-summary`.
- Sin cambios en `src/`: el namespace ya hacía lo que los tests fijan; lo que faltaba era el
  gate.

## Validación (salida real)

- `bb test kimun.ops.include-test`: Ran 5 tests containing 28 assertions, 0 failures, 0 errors.
- `bb coverage`: `148/166 namespaces covered (89.2%)`, `ops 20/23 (87.0%) direct=10` (antes
  `19/23 (82.6%) direct=9`); `kimun.ops.include` sale de la lista de no cubiertos.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
