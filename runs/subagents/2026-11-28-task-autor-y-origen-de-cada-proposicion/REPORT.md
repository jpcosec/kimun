# task-autor-y-origen-de-cada-proposicion: informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor. El coordinador lo guarda a partir de sus dos reportes finales (la entrega y un seguimiento), en forma resumida.

## Qué cambió

- **kernel/db**
  - Toda operación lleva `:how`: `:declared` (por defecto), `:observed`, `:proposed` (reservado; nada lo produce todavía) o `:calculated`. Lleva también `:by`, un string o nil.
  - Un valor inválido da `db/invalid-op`.
  - Las proposiciones, relaciones, tipos, vistas, plugins y comandos guardan `:how` y `:by`.
  - `:also-at` conserva el `:how` y el `:by` de cada aparición.
- **declare**
  - `:by` sale del metadato de la forma (`^{:by "jp" :at "..."}`). Sin metadato es nil.
  - Lo que emite un `(reading …)` es `:observed`, con `:by "reading <archivo>:<línea>"`.
  - Funciones nuevas: `reading-by` y `authored`, que firma una forma.
- **reading, session y core_plugins**: propagan `:how` y `:by`.
- **graph_db y views**: las aristas traen `:how` y `:by`. Lo que sale de los puntos de los nombres viene marcado como calculado: `:parent-how`, `:how` del grupo y `:ancestors-how`.
- **declared_anchors**: las filas traen `:how` y `:by`, que usa el hover del documento.
- **sexpr_sdk**
  - `declare-add!` acepta `{:by}` y escribe la forma firmada.
  - `resolve-ref` de `prop:` devuelve `:how` y `:by`.
- **Entradas con autor explícito**
  - Nuevo `kimun.host.author/resolve-author` (y `host.git/user-name`). El orden de resolución es: `--by` o `:by`, luego `KIMUN_AUTHOR`, luego `git config user.name`, y por último `kimun-<entrada>`.
  - Entradas cubiertas: CLI `declare add` (`--by`, `--entry`), MCP `kimun_declare_add` (argumento `by`, entrada `mcp`), HTTP `/api/author/declare` (entrada `http`) y el bridge web (`resolve_author`).
- **Web**
  - `src/graph/provenance.js` arma la etiqueta: «declarada por X», «declarada (sin autor)», «observada (lectura archivo:línea)» o «calculada».
  - Se muestra en el inspector del grafo y en el hover del documento.

## Tests

- **Nuevos**
  - db-test: `every-proposition-says-how-it-is-known-and-by-whom`.
  - declare-test: `who-said-it-comes-from-the-metadata-of-the-form` y `what-a-reader-emits-is-observed-by-its-reading`.
  - views-test: `edges-say-who-said-them-and-dotted-ancestors-are-calculated`.
  - sexpr-sdk-test: `declare-add-with-an-author-says-who-wrote-it`.
  - `cli.declare-fixes-test/add-signs-the-form-with-its-author`.
  - Casos nuevos en mcp-test, incluido el proceso real.
  - Caso nuevo en el test HTTP.
  - Bridge: `TestResolveAuthor`.
  - vitest: `provenance.test.js`.
  - e2e `relation.spec.js`: «declarada por Ana E2E».
- **Ajustados por la forma nueva de los datos**: `declare_test`, `declare_project_test`, `declare_fixes_test`, `generate_test`, `db_test` y `views_test`. Las comparaciones de archivos firmados con hora pasan a regex.
- **Mutación**: cada test nuevo falla sin su cambio.

## Números

- `bb lint`: ok, 136 archivos.
- Corrida amplia con 43 namespaces: 329 tests, 3008 aserciones, 0 fallas.
- `bb oracle`: 0 diferencias.
- bridge: 17.
- vitest: 159.
- build: ok.
- e2e: 11.

## Desvíos (aceptados por el coordinador)

1. Un nodo cuyo padre sale de un tipo ligado lleva `:parent-how` nil: ese padre viene de un `type-of` declarado, no de los puntos.
2. Una operación del kernel sin `:how` cuenta como declarada.
3. El `:at` del metadato queda en el archivo y no en la proposición.
4. Si el metadato va en la línea anterior, `:line` es la línea del `^`.
5. Si una relación se declara dos veces, gana el `:by` de la primera.

## Pendientes

- El último recurso `kimun-<entrada>` no tiene test, porque esta máquina tiene un `user.name` de git global.
- No hay e2e del hover del documento.
- `:parent-how` no se muestra en la web.
- `datalog/db->datoms` no proyecta `:how` ni `:by`.
