# task-legibilidad-del-grafo-por-foco — REPORT

Worktree `/home/jp/proyectos/kimun-vistas` (rama `feat/vistas-y-grafo`). Sin commit.

## Qué cambió

- `src/kimun/plugins/views.cljc`: en modo `:focus`, `candidates` devuelve también las
  distancias del BFS existente (respeta `:direction`). Con `:edges "tree"` (defecto) se
  conservan todas las aristas entre nodos conservados cuyos extremos están a distancias
  consecutivas (|d(a)-d(b)| = 1, no solo el árbol BFS); las de igual distancia se descartan y
  se cuentan en `:hidden-edges`. `:edges "all"` = comportamiento anterior (`:hidden-edges 0`).
  `:query` y `:hierarchy` no cambian y no llevan `:hidden-edges`.
- `src/kimun/kernel/db.cljc` (`check-view-spec`): `:edges` debe ser `"tree"` o `"all"`, si no
  `:view/invalid`.
- `prototypes/kimun-web/bridge/server.py`: `edges` en `_VIEW_SPEC_KEYS`.
- `prototypes/kimun-web/src/graph/toFlowElements.js`: `FAN_OUT_THRESHOLD = 12` exportado,
  `fanKey`, `foldFans` (hoja = nodo con exactamente una arista dibujable en la respuesta, que
  no es el foco ni padre de otro nodo; clave (hub, relación, dirección); >12 hojas → nodo
  `fanout` `'+N <relación>'` en el contenedor del hub, salvo que la clave esté en `expanded`);
  `applyLayout` convierte las secciones ELK (startPoint, bendPoints, endPoint) a coordenadas
  absolutas sumando la posición absoluta del `container` que ELK informa, y deja la arista
  como tipo `routed` con `data.points` (fallback `floating` si ELK no la ruteó, p. ej. aristas
  hacia el propio contenedor); `markSelection(flow, selectedId, focusId)` atenúa
  (`dimmed`) las aristas que no inciden en la selección, o en el foco sin selección; sin
  ninguno nada se atenúa; `viewRequest` manda `edges: "all"` con `controls.allEdges` solo
  alrededor de un foco.
- `src/components/RoutedEdge.jsx` (nuevo): path por los puntos con esquinas redondeadas,
  etiqueta en el punto medio de la polilínea.
- `src/components/GraphCanvas.jsx`: tipo de arista `routed`; nodos `fanout` con `data-fan`,
  clic → `onExpandFan(key)`.
- `src/views/GraphView.jsx`: interruptor `Todas las aristas` (Switch, deshabilitado fuera
  de un foco), insignia `N aristas ocultas` si `hidden-edges > 0`, estado local `expanded`
  que se reinicia con cada respuesta nueva y re-layout al expandir.
- `src/styles/globals.css`: `.react-flow__edge.dimmed { opacity: 0.15 }` (en el `g` del
  borde, así también se atenúa la etiqueta) y estilo del nodo abanico.
- `src/views/NotationView.jsx` (+ su test): `notationRequest` pide `edges: "all"` para el
  foco — ver Desvíos.

## Validación (todo verde)

- `bb lint`: `rings and docstrings ok: 135 files` (`lint.txt`).
- views_test: 8 tests, 58 aserciones, 0 fallos (`directed.txt`). Además 16 namespaces
  relacionados juntos (views, notation, spec-export, sexpr-sdk, graph-db, tour, db, generate,
  repl, declare, main, …): 139 tests, 1215 aserciones, 0 fallos (`directed-wide.txt`).
- pytest bridge: 14 passed (`bridge.txt`).
- `npm test`: 18 archivos, 141 tests; `npm run build` ok (`web-unit-build.txt`).
- `npm run test:e2e`: 9 passed (`e2e.txt`).

## Pruebas nuevas y qué discriminan

- `views_test/focus-keeps-traversal-edges-unless-all`: fixture con aristas laterales a
  distancia 1 y 2 y una arista consecutiva fuera del árbol BFS (D→C): tree la conserva,
  oculta las 3 laterales, `:hidden-edges 3`; `"all"` las devuelve y `:hidden-edges 0`; mismos
  nodos; hierarchy sin `:hidden-edges` y con la arista lateral.
- `invalid-specs-raise-view-invalid`: + `{:edges "some"}` y `{:edges :all}`.
- bridge: `hidden-edges` en la respuesta, `edges: "all"` pasa, `edges: "some"` → 400
  `view/invalid`.
- toFlowElements: atenuación (selección gana al foco; sin ninguno nada); rutas ELK
  absolutas (primer/último punto en el borde de la caja absoluta del origen/destino, incluida
  una arista dentro de un grupo anidado de dos niveles; la arista hacia el propio contenedor
  queda `floating`); abanico (14 hojas con una que tiene otra arista → `+13 usa`; con 13 no se
  pliega; con la clave en `expanded` se despliega); `viewRequest` con `allEdges`.
- e2e `hides the edges between nodes at the same distance until the switch shows them all`:
  triángulo svc.a/b/c: `3 nodos · 2 aristas`, `1 aristas ocultas`, 2 aristas `routed`,
  ninguna atenuada; interruptor → 3 aristas, 1 atenuada; de vuelta → 2.

Mutación (`mutation.txt`): revertir `src/` hace fallar 5 aserciones de views_test (las
nuevas); revertir server.py/toFlowElements.js/NotationView.jsx hace fallar el test de bridge
(400 `Unknown view spec field: edges`) y 5 tests de vitest. Restaurado idéntico.

## Métrica (repo real, foco kimun.kernel.db, profundidad 2) — `metric.txt`

- view-data: antes 534 aristas (= `:edges "all"` hoy: 102 nodos, 534 aristas); después 164
  aristas, `:hidden-edges 370`.
- Dibujadas en la web: 122 aristas (todas `routed`), 72 nodos de React Flow, un abanico
  `+43 requires-ns`, 108 aristas atenuadas (foco seleccionado). Con `Todas las aristas`: 534.
- Capturas: `graph-real-repo-namespace-after.png` y `graph-real-repo-namespace-all-edges.png`.

## Desvíos y ambigüedades

1. **Notaciones**: `render-view`/`export-spec` usan `view-data`, así que el defecto `tree`
   cambiaba las notaciones sobre un foco (e2e `notation.spec.js`: el statechart de Vigente
   perdía la transición Revision→Publicado, ambos a distancia 1). Como la tarea deja las
   notaciones fuera, la vista de notación pide `edges: "all"` para el foco
   (`NotationView.jsx`, archivo fuera de la lista de alcance). Queda abierto: una vista
   declarada con `:focus` dibujada como notación, y `render-view`/`export-spec` desde el
   REPL/CLI/MCP, sí reciben aristas `tree` salvo que el spec diga `:edges "all"`. Opciones:
   (a) dejarlo así (un spec significa lo mismo en todas partes), (b) que `render-view` y
   `export-spec` usen `"all"` por defecto cuando el spec no lo fija.
2. `globals.css` (fuera de la lista de alcance) para la opacidad y el estilo del abanico.
3. El conteo `N nodos · M aristas` sigue siendo el de la respuesta (no el dibujado tras
   plegar abanicos).

## Límites

- Una hoja de un abanico plegado que estaba en otro contenedor desaparece de él; un grupo que
  queda vacío no se dibuja.
- Al expandir un abanico se rehace el layout completo (posiciones cambian).

## Coordinador: decisión sobre el desvío 1 (2026-11-28)
Se tomó la opción (b). `views/view-data` acepta un tercer argumento `{:default-edges "tree"|"all"}`. El explorador de grafo conserva `"tree"`. `render-view` y `export-spec` piden `"all"` desde cualquier superficie (REPL, CLI, MCP, HTTP), porque un diagrama con significado, como un statechart, no puede perder las relaciones entre nodos que están a la misma distancia del foco. Un `:edges` explícito en el spec siempre gana. El test `drawing-a-notation-keeps-every-edge-by-default` (views_test) lo cubre: quitar el default en `sexpr_sdk.cljc` lo hace fallar.
