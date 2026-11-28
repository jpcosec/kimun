# task-vistas-como-query-con-jerarquia — informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor; el coordinador lo guarda con el texto de su reporte final (resumido en la forma, sin cambiar hechos ni números).

## Archivos
- `src/kimun/plugins/views.cljc` (nuevo): `view-data`, `relation-name`, `relation-ancestors`, `relation-matches?` y `default-limit` (200).
- `src/kimun/kernel/db.cljc`: operación `:def-view` en `(:views db)` con `{:name :doc :spec :context :at}`, `check-view-spec` (lanza `:view/invalid`), `view-selectors` y `views`.
- `src/kimun/kernel/repl.cljc`: formas `(def-view name doc spec)` y `(views)`.
- `src/kimun/engine/session.cljc`: macro `def-view`, `(views)` y el espacio de error `view` en `unwrap-error`.
- `src/kimun/surface/declare.cljc`: `def-view` en el vocabulario del lector y `:views` en el resultado. Una vista inválida da `:view/invalid` con `:file` y `:line`.
- `src/kimun/plugins/sexpr_sdk.cljc`: `view-data`, entradas de catálogo `view-data` y `views`; `resolve-reference` de `view:n` devuelve `:exists true`, `:origin :own` y `:doc` si está declarada, y `ref/unknown` si no.
- `src/kimun/surface/errors.cljc`: `:view/unknown` sale con exit 1 y el resto de `view/*` con exit 3.
- `prototypes/kimun-web/bridge/server.py`:
  - `POST /api/view` recibe `{spec}` o `{view}`; `GET /api/views` lista las vistas.
  - Códigos: 400 para view/invalid y ref/invalid; 404 para view/unknown y ref/unknown.
  - Es un POST de solo lectura, así que también se permite en modo read-only.
  - Las claves del spec van en lista blanca y los valores tienen que ser escalares o listas de strings, para impedir inyección de código.
  - `query` viaja como texto EDN y se lee con `clojure.edn`.
- `prototypes/kimun-web/src/services/kimunClient.js`: `viewData` y `listViews`.
- Pruebas: `test/kimun/plugins/views_test.cljc` (nuevo, 7 tests), un test nuevo del bridge y 2 de vitest. Se ajustó `sexpr_sdk_test` porque una vista no declarada ahora da `ref/unknown`, como manda la decisión de la tarea.

## Salida
`{:spec :nodes [{:id :kind :label :types :parent :origin}] :edges [{:id :source :target :relation :relation-ancestors :context}] :groups [{:id :label :parent}] :truncated}`. Si se pidió una vista declarada se agrega `:view`, y en una query se agrega `:rows`.

## Validación
- `bb lint`: ok, 133 archivos.
- Tests dirigidos:
  - views-test: 7 tests, 48 aserciones, 0 fallas.
  - declare-test: 9 tests, 65 aserciones, 0 fallas.
  - repl-test: 3 tests, 23 aserciones, 0 fallas.
  - sexpr-sdk-test: 5 tests, 74 aserciones, 0 fallas.
- pytest del bridge: 12 pasan.
- vitest: 43 pasan.
- Corrida mixta de 23 namespaces: 167 tests, 1084 aserciones, 0 fallas.
- `bin/kimun include check`: exit 0.
- smoke.txt: el foco `RingZeroNamespace` con profundidad 1 da 3 nodos y 2 aristas `isa`.
- mutation.txt: sin el cambio fallan todos los tests nuevos; quitando un archivo por vez, cada uno tiene su falla (declare, session, repl y sdk).

## Decisiones del ejecutor (aceptadas por el coordinador)
1. En una vecindad, `:types` filtra los nodos al recorrer (el foco siempre entra); en query y en jerarquía filtra el resultado. Solo cuentan los tipos enlazados.
2. `:relations` y `:types` se aplican en los tres modos.
3. Las aristas de una vecindad son todas las que unen nodos conservados y pasan el filtro.
4. El `:parent` de un nodo que no es término es su tipo (el nodo o `group:T`).
5. Una jerarquía usa coincidencia por puntos y solo entran términos.
6. Un foco que no es nodo da `ref/unknown` (404); uno mal formado da `ref/invalid` (400).
7. Los ancestros de una relación se calculan sobre el nombre después de `/`; no se tocó `types.cljc`.
8. `:direction` y `:query` aceptan string, porque así llegan desde JSON.
9. Redefinir una vista con el mismo nombre la reemplaza.

## Límites
- `view` en `unwrap-error` no se probó por separado.
- Los exit codes de `view/*` no tienen una aserción propia.
- Las e2e no se corrieron, porque no eran requisito de esta tarea.
