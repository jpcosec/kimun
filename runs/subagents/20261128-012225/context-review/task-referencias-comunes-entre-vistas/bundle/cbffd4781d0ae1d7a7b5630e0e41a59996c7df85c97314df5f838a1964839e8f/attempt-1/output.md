## REFORMULACION
**Propósito:** unificar la navegabilidad y el lenguaje semántico entre vistas separadas, reemplazando IDs ad hoc por referencias canónicas parseables.
**Resultado:** namespace `kimun.kernel.ref` (anillo 0, sin I/O) con parse/render/label para ocho clases; `graph-db/node-id` delega en `ref/render` conservando IDs; SDK expone `ref` y `resolve-ref` con origen, estado, tipos y vistas; bridge `GET /api/resolve?ref=` y `resolveRef` en el cliente; tests nuevos/actualizados y registro en `check_rings`/`architecture`.
**Repo:** `/home/jp/proyectos/kimun`.
**Límites:** no cambiar la UI; el namespace no realiza I/O.

## AMBIGUEDADES
1. «segun la tabla de §3.1» — la tabla no está en el input; obliga a inventar la gramática exacta (separadores, escapes, forma canónica) de las ocho clases.
2. «at: usa 'at:<ruta>#<edn del vector localizador>' igual que hoy graph-db» — «igual que hoy» remite a código no provisto; obliga a inventar el formato vigente.
3. «view: se acepta siempre como :unknown-kind» frente a «error tipado ref/unknown si no existe» — no aclara cuándo aplica `ref/unknown` ni si `view` produce `:kind :view` o `:unknown-kind`.
4. «Que existe significa: ... aparece en alguna proposicion, tipo o binding ... aparece en (preview) ... es una relacion declarada» — no indica funciones, sesión ni corpus; obliga a inventar las consultas.
5. «:status ... desde (anchors {:path ..})» — no define cómo distinguir `:changed` de `:missing`; obliga a inventar el criterio (hash, comparación).
6. La validación incluye `sexpr-sdk-test`, pero el Scope solo nombra `sexpr_sdk.cljc`; no aclara si puede editarse ese test.

## DRY-RUN
**Lecturas:** TaskDoc, `docs/v2/drafts/diseno-vistas-y-grafo.md` §3.1, `ref.cljc` (nuevo), `graph_db.cljc`, `sexpr_sdk.cljc`, tests de ref/graph_db/sexpr_sdk, `bridge/server.py` y su test, `kimunClient.js`, `scripts/check_rings.clj`, `kimun/architecture.clj`.
**Cambios previstos:** crear `ref.cljc` con parse/render/label; delegar `node-id`; añadir `resolve-ref` y catálogo; endpoint y cliente; registro de anillo; tests.
**Dependencias:** bb, pod treesitter, memcap, flock, sesión/BD viva y APIs `anchors`/`preview`/`type-bindings`.
**Validaciones futuras:** los cinco comandos listados en el TaskDoc.

## FUTURO
Un humano confirma la tabla §3.1 y el criterio de anclajes; otra tarea introduce `def-view`; se decide si se toca la UI (fuera de alcance) y si se actualiza `sexpr_sdk_test`.
