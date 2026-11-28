# task-web-navegador-de-documentos: informe del ejecutor

> El harness no dejó que el ejecutor escribiera este archivo. Lo guarda el coordinador con el contenido de su reporte final, resumido.

## Backend
- **`declared_anchors.cljc`:** nueva función `endpoint-ref`. Cada fila de anclaje trae `:ref` y `:other-ref` canónicas. Llegan a `/api/anchors`, a `sdk/anchors` y a `decompose-doc`.
- **`generate.cljc`:** el `:origin` de cada bloque de `(preview)` trae `:ref`.
- **`views.cljc`:**
  - Foco `doc:<ruta>`: los anclajes de ese archivo, a distancia 0, más su vecindad.
  - Un documento sin marcado responde vacío.
  - La respuesta trae `:focus-nodes`.
- **`sexpr_sdk.cljc`:** `resolve-ref` de un `doc:` trae `:generated`.

## Web
- **Dependencia nueva:** `markdown-it` ^14.3.3, instalada con `npm install`.
- **`src/documents/documentModel.js`** (puro): filtro y agrupación, estados, `rowRef`, que usa el `ref` del backend y, si falta, cae a `anchorRef`, y vínculos relativos.
- **`src/views/DocumentView.jsx`:**
  - Sin ref: navegador con filtro, segmentos Todos/Markdown/Código y agrupado por carpeta.
  - Con `doc:` o `at:`: lector. Los bloques se renderizan con markdown-it y se resaltan según el peor estado de sus anclajes. Al pasar el cursor, un HoverCard muestra las proposiciones. Incluye la lista «Marcado sin tramo», el código con líneas resaltadas, vínculos relativos y los botones «Nodos del marcado» (grafo al lado), «Qué lo generó», «Abrir en IDE» y «Documentos».
  - Con `generated:`: la receta y el origen de cada bloque.
- **`src/components/RecipeOrigins.jsx`:** extraído de `CatalogWorkspace.jsx`.
- **Registro de vistas:** `document` es la vista natural de `doc:`.
- **Grafo:** se quitó la conversión `doc:`→`at:`; el foco puede ser varios nodos.
- **`RefLink`:** `resolve={false}`.

## Validación
- `bb lint`: ok, 135 archivos.
- Dirigida: 22 namespaces, 149 tests, 1699 aserciones.
- vitest: 156.
- build: ok.
- e2e: 11, incluida `document.spec.js`.
- bridge: 14.
- Mutación: con `src/` revertido hay 12 fallas y 1 error.

## Tests ajustados
- `navigation.spec.js`: `doc:` se abre ahora en `document`.
- `viewRegistry.test.js`
- `toFlowElements.test.js` y `notationView.test.js`: sin la conversión `doc:`→`at:`.
- `generate_test` (surface y cli): el `:origin` trae `:ref`.

## Desvíos (aceptados por el coordinador)
1. El lector usa los `:anchors` por bloque de `decompose-doc` en vez de cruzar `/api/anchors`.
2. Se agregaron `:focus-nodes` y `:generated`, que no estaban pedidos.
3. `endpoint-ref` duplica `graph-db/node->ref`, porque los anillos no dejan que surface dependa de plugins. Un test fija que dan lo mismo. Queda como deuda: que graph-db delegue en `endpoint-ref`.
4. Los anclajes se siguen abriendo en el IDE por defecto.

## Capturas
- `document-with-graph.png`
- `document-real-repo-code.png`: `db.cljc` con 4 anclajes vigentes y el grafo del marcado.
- `document-real-repo.png`: `README.md`. Ningún `.md` del repo tiene anclajes declarados.

## Pendientes
- Un `:span` resalta el bloque entero.
- En código hay un solo color de resaltado.
- El tooltip incluye al propio anclaje.
- Los vínculos relativos solo tienen prueba en vitest.
