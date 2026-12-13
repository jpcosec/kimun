## REFORMULACION

**Propósito:** que kimun pueda leer stores SLDB v1 (`.sldb`) en modo read-only, sin tocar el repo sldb ni SLDB_1, desbloqueando consumidores que hoy no pueden leer v1.

**Resultado:** ingest en `src/kimun/ops/ingest.cljc` más comando CLI, que emite documentos/proposiciones como statements/declarations kimun y reporta pérdidas por documento en `:lost` con motivo (nunca descarte silencioso); fixture v1 en repo y prueba read-only sobre copia temporal de `SLDB_1/deskops/.sldb`, con conteos contrastados contra deskops.

**Repo:** kimun (ops, CLI, specs, tests/fixtures).

**Límites:** IN: ingest nuevo, registro CLI/specs, test+fixture, nota opcional en docs. OUT: escribir v1, modificar SLDB_1, wrapper Python, plugin wiring, rama untrack-remove; lectura de SLDB_1 solo como referencia.

## AMBIGUEDADES

1. «new or existing CLI command namespace under src/kimun/face/cli/commands/» — no fija cuál; obliga a inventar nombre y ruta del namespace.
2. «envelope contract like sibling commands» — no transcribe el contrato; obliga a inventar la forma del JSON.
3. «in kimun statement form already used by declare (see kimun.lib.declare)» — no se cita el esquema; obliga a inventar campos y estructura.
4. «extract_model_data equivalent semantics» — no define semántica; obliga a inventar reglas de extracción.
5. «index.sqlite role (derived? when present)» — no aclara si se lee o se ignora; obliga a inventar la decisión.
6. «docs/v2/10-escala.md:196 area note if fitting» — «if fitting» sin criterio; obliga a inventar cuándo aplica.
7. «compare document counts with deskops list/doctor output» — sin comandos ni formato exactos; obliga a inventar el parseo.

## DRY-RUN

**Lecturas (hipotéticas):** TaskDoc; `test/kimun/ops/ingest_test.cljc`; `runs/subagents/2026-12-12-ingest-v1/result-summary.md`; commit `95ba6aa…`; lectores v1 en SLDB_1 (referencia); `kimun.lib.declare`; comandos CLI hermanos y `specs.cljc`; `docs/v2/10-escala.md`.

**Cambios previstos:** crear `ingest.cljc`; añadir/registrar comando CLI y specs; crear test y fixture `test/fixtures/v1-store/`; nota doc opcional.

**Dependencias:** maquinaria de modelos kimun, formato declare, bb/oracle, copia temporal en `/tmp` o `/dev/shm`.

**Validaciones futuras:** `bb lint`, `bb test kimun.ops.ingest-test`, `bb oracle`, `bin/kimun include check`. Nada ejecutado.

## FUTURO

Otro nodo produce el wrapper Python y los consumidores; el humano valida el contrato de envelope y decide si la nota en docs aplica; la comparación de conteos contra deskops requiere inspección humana.
