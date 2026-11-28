## REFORMULACION
Propósito: crear un namespace de anillo 0 `kimun.kernel.ref` para parsear y renderizar referencias canónicas, reutilizarlo en `graph-db/node-id`, exponer `(ref s)` y `(resolve-ref s)` en el SDK y un `GET /api/resolve?ref=` en el bridge. Resultado: referencias estables y resolubles, con tests de parseo/renderizado, compatibilidad de IDs actuales y resolución de término, anclaje y doc. Repo: `/home/jp/proyectos/kimun`. Límites: solo los archivos listados; `ref.cljc` sin I/O; no cambiar la UI; no alterar los IDs actuales de graph-db.

## AMBIGUEDADES
1. «el SDK expone (ref s) y (resolve-ref s)»: no define qué devuelve `(ref s)` —¿mapa parseado, string renderizado o constructor?—; obligaría a inventar su contrato.
2. «GET /api/resolve?ref= via REPL»: no fija forma de respuesta, códigos HTTP ni traducción de errores; obligaría a inventar el contrato del bridge.
3. «:status (para anclajes: :resolved|:changed|:missing...)»: no indica `:status` para las demás clases; obligaría a inventar un valor.
4. «error tipado ref/unknown si no existe»: no define qué significa “existir” para `files:`, `prop:`, `rel:` o `view:`; obligaría a inventar el criterio de existencia.

## DRY-RUN
Lecturas: TaskDoc, `docs/v2/drafts/diseno-vistas-y-grafo.md` §1 y §3.1, `graph_db.cljc` y su test, `sexpr_sdk.cljc`/catálogo, `bridge/server.py` y tests, `kimunClient.js`, `check_rings.clj` y `architecture.clj`. Cambios previstos: nuevo `ref.cljc` con `parse`/`render`/`label`; delegación en `node-id`; `ref`/`resolve-ref` y entradas de catálogo; endpoint y `resolveRef`; tests nuevos/actualizados; listas de anillo/arquitectura si procede. Dependencias: formato exacto del `node-id` actual, convenciones del SDK, sesión viva y REPL del bridge. Validaciones futuras: `bb lint`, tests de `ref-test`, `graph-db-test`, `sexpr-sdk-test` y `pytest` del bridge. No se ejecuta nada.

## FUTURO
El ejecutor deberá leer el código existente para conservar el formato actual. Un humano decidirá la aceptación del contrato del bridge y el cierre de la tarea.
