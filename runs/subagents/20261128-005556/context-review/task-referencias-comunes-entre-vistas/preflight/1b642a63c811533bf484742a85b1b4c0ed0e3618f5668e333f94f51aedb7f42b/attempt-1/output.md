## REFORMULACION

**Propósito:** habilitar navegabilidad y un "lenguaje semántico común" entre vistas separadas, porque hoy los IDs de nodo se arman ad hoc en `kimun.plugins.graph-db/node-id` y no se pueden parsear ni resolver.

**Resultado:** namespace `kimun.kernel.ref` (anillo 0, sin I/O) con `parse`/`render`/`label` de 8 clases (`term, at:, doc:, files:, generated:, prop:, rel:, view:`); `graph-db/node-id` delegando en él; SDK con `(ref s)` y `(resolve-ref s)` contra sesión viva; bridge `GET /api/resolve?ref=`; cliente `resolveRef`.

**Repo:** `/home/jp/proyectos/kimun`.

**Límites:** fuera cambiar la UI; el alcance son solo los archivos listados (ref.cljc nuevo, graph_db.cljc, sexpr_sdk.cljc, ref_test.cljc nuevo, graph_db_test.cljc, bridge/server.py + test, kimunClient.js).

## AMBIGUEDADES

1. "graph-db/node-id delega en ref/render sin cambiar los IDs actuales": si `render` antepone prefijos, delegar cambiaría los IDs; obligaría a inventar un mapeo de compatibilidad.
2. "view: se acepta siempre como :unknown-kind" frente a `:view` en la lista de kinds de `parse`: obligaría a inventar si `parse` emite `:view` o `:unknown-kind` y qué devuelve `resolve-ref`.
3. "un termino aparece en alguna proposicion, tipo o binding": no indica consulta/índice; obligaría a inventar la API de búsqueda.
4. "at:<ruta>#<edn del vector localizador> igual que hoy graph-db": remite a código no incluido; obligaría a inventar el formato del vector.
5. "resolve-ref sobre el repo devuelve ... para un termino, un anclaje de src/kimun/kernel/db.cljc y un doc": no nombra término ni doc; obligaría a inventar ejemplos.
6. "Bridge GET /api/resolve?ref= via REPL": no especifica cómo el bridge accede a la sesión REPL; obligaría a inventar el canal.

## DRY-RUN

**Lecturas:** `graph_db.cljc`, `sexpr_sdk.cljc`, `check_rings.clj`, `architecture.clj`, `bridge/server.py` + tests, `kimunClient.js`, `db.cljc`, `docs/v2/drafts/diseno-vistas-y-grafo.md §§1,3.1`.

**Cambios previstos:** crear `ref.cljc` y `ref_test.cljc`; editar `graph_db.cljc`, `sexpr_sdk.cljc`, `bridge/server.py` (+test), `kimunClient.js`; posible edición de `check_rings.clj`/`architecture.clj`.

**Dependencias:** pod treesitter, memcap, bb, python3/pytest, sesión REPL viva para el bridge.

**Validaciones futuras:** `bb lint`; tests de ref, graph-db y sexpr-sdk; pytest del bridge; Done-When (8 clases, round-trip, IDs estables, `resolve-ref` real, endpoint).

## FUTURO

- La tabla §3.1 (doc externo) fija formatos exactos.
- La tarea `def-view` define el comportamiento real de `view:`.
- Un humano/otro nodo decide si hay que tocar `check_rings`/`architecture`.
- Disponibilidad de sesión REPL para el bridge.
- Cambios de UI: otra tarea.
