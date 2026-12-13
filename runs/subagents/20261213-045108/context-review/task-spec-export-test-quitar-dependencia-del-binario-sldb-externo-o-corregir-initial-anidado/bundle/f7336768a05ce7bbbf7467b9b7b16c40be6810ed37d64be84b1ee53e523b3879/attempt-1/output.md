## REFORMULACION

Propósito: corregir el fallo de `kimun.lib.notation.spec-export-test` (`state-spec-validates`) que aparece en este entorno porque el test invoca el binario externo `sldb notations validate`. El resultado debe ser un test determinista, sin dependencia por defecto de un binario externo "dirty". Repo: `kimun`, tocando como máximo `src/kimun/lib/notation/spec_export.cljc` (solo si se corrige la exportación) y `test/kimun/lib/notation/spec_export_test.cljc`. Límites: `SLDB_1` es solo referencia de lectura; fuera de alcance cambios en el validador y en otro código de notación.

## AMBIGUEDADES

1. "either kimun export emits a contract-valid initial (top-level ancestor) with updated expectations, or external validation is gated behind an explicit env opt-in" — deja abierta la decisión central; obligaría a inventar qué rama ejecutar.
2. "find any spec in kimun docs for state initial semantics" — no nombra documento ni ruta; obligaría a inventar dónde buscar el contrato.
3. "like no-sldb path" — presupone una ruta existente de omisión; obligaría a inventar su comportamiento exacto.
4. "without depending on the dirty external sldb binary" frente a la rama 1, que sigue validando con el binario: obligaría a decidir si "sin dependencia" significa no invocarlo nunca o solo no exigirlo.
5. "Run targeted test in this env (dirty sldb on PATH)" — asume un estado del entorno no verificado en el input; obligaría a inventar la disponibilidad del binario.

## DRY-RUN

Lecturas previstas: TaskDoc, `spec_export_test.cljc`, `spec_export.cljc`, resumen `runs/subagents/2026-12-12-spec-export/result-summary.md`, objeto `d3f7b1f…`, y validador en `SLDB_1/sldb` (solo lectura). Cambios previstos: rama A, calcular `initial` como ancestro superior en `spec_export.cljc` y ajustar el mapa esperado en el test; rama B, condicionar `sldb-validates!` a `KIMUN_TEST_SLDB_VALIDATE=1` con omisión y aviso documentados en el test. Dependencias: binario `sldb` en PATH, tareas `bb`, entorno de test. Validaciones futuras: `bb lint`, `bb test kimun.lib.notation.spec-export-test`, `bb oracle`. Nada se ejecuta aquí.

## FUTURO

La elección de rama requiere decisión humana o evidencia del contrato del validador (otro nodo/lectura externa). La grabación de la rationale en el result summary corresponde al ejecutor posterior. Es una tarea única de depuración, no un agregado ejecutable.
