# Integrar React Flow en el grafo

Se implementó el corte en `prototypes/kimun-web` sin commit, sin tocar `desk/` ni `main`.
El grafo imperativo de `src/graph.js` fue reemplazado por el adaptador puro
`src/graph/toFlowElements.js` y el componente `src/components/GraphCanvas.jsx` sobre
`@xyflow/react` 12.12.1. Se conservaron la selección de documento desde el nodo y desde las
conexiones relacionadas, la vecindad, el zoom/paneo/centrado y el comportamiento responsive.

## Cambios

- `prototypes/kimun-web/package.json` y `package-lock.json`: se añadió `@xyflow/react@^12.12.1`.
- `prototypes/kimun-web/src/graph/toFlowElements.js`: transformación pura
  `demoNodes + descriptions + selectedId -> {nodes, edges}`. Usa las coordenadas deterministas
  de `demoNodes`, `origin: [0.5, 0.5]`, excluye auto-enlaces, referencias duplicadas y destinos
  inexistentes, marca el nodo seleccionado y las aristas activas, y filtra la vecindad.
- `prototypes/kimun-web/src/components/GraphCanvas.jsx`: `ReactFlowProvider`, `ReactFlow`,
  nodos de documento, controles propios (`#zoom-in`, `#zoom-out`, `#fit-graph`), leyenda y
  tip. La selección de nodo llama a `onSelectNode(node.id)`, que `GraphPane` conecta con
  `SELECT_NODE` de la máquina XState.
- `prototypes/kimun-web/src/components/GraphPane.jsx`: mantiene la cabecera, el botón
  **Vecindad**, el contador y la lista de conexiones entrantes/salientes; delega el canvas a
  `GraphCanvas`.
- `prototypes/kimun-web/src/style.css`: estilos de nodo/arista adaptados a React Flow;
  se retiraron `.graph-focal`, `.graph-stage` y el SVG imperativo.
- `prototypes/kimun-web/src/graph.js`: eliminado al quedar sin consumidores.
- Pruebas nuevas:
  - `src/graph/__tests__/toFlowElements.test.js` (8 nodos, 12 aristas de demo, auto-enlaces,
    selección, vecindad).
  - `src/graph/__tests__/edgeGeometry.test.js` (intersecciones, centros coincidentes, tamaños
    cero/ausentes y posiciones absolutas internas).
  - `src/graph/__tests__/readingViewport.test.js` (encuadre determinista, origen centrado,
    grafos que no caben).
  - `e2e/graph.spec.js` (render, click de nodo, documento relacionado, vecindad, zoom, paneo,
    centrado y viewport estrecho).

## Reutilización de graph-ui

No se importó código desde `/mnt/ssd/...`: se copiaron/adaptaron primitivas puras y patrones
compatibles, dejando el motivo en comentarios junto al código. Las dependencias específicas de
SLDB se evitaron deliberadamente.

| Origen en graph-ui | Destino en este worktree | Qué se reutilizó / adaptó |
| --- | --- | --- |
| `apps/review-workbench/src/features/graph-editor/L2-canvas/edges/edge-helpers.ts` | `src/graph/edgeGeometry.js` | `getNodeIntersection`, `getEdgePosition`, `getEdgeParams` y los helpers de tamaño/origen. Se añadieron guardas para centros coincidentes, dimensiones cero/ausentes y posiciones no finitas. |
| `apps/review-workbench/src/features/graph-editor/L2-canvas/edges/FloatingEdge.tsx` | `src/components/FloatingEdge.jsx` | `useStore(nodeLookup)`, `getEdgeParams`, `getBezierPath` y `BaseEdge`. Se retiraron `ui-store`, notación, reglas de encoding, Tailwind y la etiqueta hover. |
| `apps/review-workbench/src/features/graph-editor/L2-canvas/GraphCanvas.tsx` | `src/graph/graphFilters.js` y `src/graph/toFlowElements.js` | `keepEdgesBetween` y la semántica del modo foco de `applyCanvasFilters`: nodo seleccionado + extremos de aristas incidentes, y sólo aristas con ambos extremos visibles. |
| `frontends/mindmap/views/documents/map/map-view.js` | `src/components/GraphCanvas.jsx` | Patrón `ResizeObserver` + `requestAnimationFrame` + `setViewport` para reencuadrar al cambiar el tamaño del canvas. |
| `frontends/mindmap/views/documents/map/projection.mjs` | `src/graph/readingViewport.js` | `readingViewport` como cálculo puro del viewport. Se adaptó para respetar `origin`, dimensiones medidas y el techo 1.12 del prototipo. |
| `frontends/mindmap/views/documents/flow/flow-view.js` | `src/graph/toFlowElements.js` | Patrón de aristas activas por nodo seleccionado, marcador `arrowclosed` y datos de presentación; no se reutilizó su layout ni su inspector. |

Dependencias evitadas y por qué:

- `@/stores/graph-store`, `@/stores/ui-store`, `registry`, tipos `ASTNode`/`ASTEdge`,
  `graphMaps` y la proyección jerárquica del mapa: pertenecen al estado y al modelo de SLDB.
  Este prototipo mantiene su estado en XState y sus datos en `demo.js`/`projections.js`.
- `dagre` de `flow-view.js`: la demo ya trae posiciones deterministas en `demoNodes`; añadirlo
  habría cambiado el layout sin necesidad.
- Tailwind, `MiniMap`, toolbar contextual e inspector de graph-ui: la tarea pide conservar la
  interfaz actual del prototipo, no replicar el workbench de revisión.
- Rutas absolutas o alias de graph-ui: se evitó cualquier import externo al worktree; sólo se
  portaron funciones puras.

## Interacciones conservadas

- Click en nodo: `GraphCanvas -> GraphPane -> App -> SELECT_NODE` y apertura del documento.
- Click en chip de conexión: abre el documento relacionado (saliente o entrante).
- **Vecindad**: filtra nodos y aristas al documento seleccionado y sus vecinos.
- Zoom con rueda y controles, paneo arrastrando el canvas, centrado con `#fit-graph`.
- Responsive: en viewport estrecho el grafo sigue visible; al elegir un nodo se abre el editor y
  `#mobile-graph` devuelve al grafo.

## Verificación

Entorno: Node v22.23.4, npm 10.9.9. Evidencia completa en esta carpeta.

### Vitest — `runs/subagents/2026-11-25-react-flow/vitest.txt`

```text
Test Files  5 passed (5)
     Tests  28 passed (28)
```

Incluye `toFlowElements` (8 nodos, 12 aristas derivadas, auto-enlaces, selección y vecindad),
`edgeGeometry` con guardas de centros coincidentes y bounds cero, y `readingViewport`.

### Build — `runs/subagents/2026-11-25-react-flow/build.txt`

```text
✓ 151 modules transformed.
dist/assets/index-BtXUDC_p.css   43.14 kB │ gzip: 8.72 kB
dist/assets/index-XzroDD4l.js   842.17 kB │ gzip: 277.94 kB
✓ built in 8.42s
```

Vite advierte que el bundle supera 500 kB y que ignora la directiva `"use client"` de
`@xyflow/react`; no impide el build.

### Playwright — `runs/subagents/2026-11-25-react-flow/playwright.txt`

```text
Running 6 tests using 2 workers
6 passed (18.0s)
```

- `e2e/navigation.spec.js` sigue verde (navegación, anclajes, composiciones y persistencia).
- `e2e/graph.spec.js:7`: 8 nodos, 12 aristas, click en **Versiones**, documento y conexiones.
- `e2e/graph.spec.js:25`: zoom, paneo y centrado cambian el transform del viewport.
- `e2e/graph.spec.js:47`: chip de documento relacionado y filtro de vecindad (3 nodos, 3 enlaces).
- `e2e/graph.spec.js:66`: viewport 640×720, 8 nodos/12 aristas, apertura del editor y vuelta al grafo.

Capturas: `graph-desktop.png` y `graph-mobile.png` en esta misma carpeta.

## Alcance respetado

- Sólo se editó `prototypes/kimun-web` y esta carpeta de `runs/`.
- No hay commit ni cambios en `desk/`, `docs/`, `src/` de Kimun, la rama `main` ni el resto del repo.
- Backend MCP, estilos Astryx y la migración de datos quedan fuera, como pedía la tarea.
