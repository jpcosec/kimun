# task-web-notaciones-migradas-de-graph-ui: informe del ejecutor

> El harness no dejó que el ejecutor escribiera este archivo. Lo guarda el coordinador con el contenido de su reporte final, resumido.

## Migrado
- **Módulos de graph_ui** (`frontends/mindmap/views/specs/notation/`) copiados a `prototypes/kimun-web/src/notation/`: `notation.mjs`, `notation-layout.mjs`, `notation-svg.mjs`, `notation-style.mjs`, `notation-draw.mjs`, `notation-swimlanes.mjs`, `notation-deployment.mjs` y `notation.css`. Cada uno lleva una cabecera con su ruta de origen y debajo de ella es byte a byte igual al original (verificado con `diff`). No hubo que cambiar imports.
- **Tests portados a vitest** sin cambiar aserciones: `notation` (21), `notation-layout` (23), `notation-style` (9) y `notation-svg` (8). Los 7 fixtures van con ellos.
- **No migrados:** `notation-view.js` y `notation-style.js`. Son la vista htm/React Flow de graph_ui y dependen de su shell y su contexto; traerlos habría sido reescribirlos.

## Nuevo
- **Vista `notation`** (`src/views/NotationView.jsx`), registrada después de `graph`.
  - Selector con las diez notaciones.
  - Control de alcance «Qué entra» (vecindad o jerarquía) y profundidad.
  - La notación por defecto es `hierarchy` cuando el spec es una jerarquía y `component` en los demás casos.
  - Dibuja con `renderView` y luego `exportSvg` (elk).
  - Clic en un nodo: abre su ref al lado.
  - Botones «Descargar SVG» y «Descargar spec YAML»; el segundo queda deshabilitado si la notación no se puede exportar.
  - Errores y avisos aparecen en un Banner.
- **Botón «Ver como notación»** en `GraphView`.
- **Fixture e2e**: estados Borrador → Revision → Publicado → Archivado, con `Vigente` que contiene a Revision y Publicado, más `def-view arbol-app {:hierarchy "app"}`.

## Validación
- vitest: 18 archivos, 137 tests.
- `npm run build`: ok.
- e2e: 8 de 8.
- 7 mutantes, todos atrapados.
- Capturas:
  - `notation-statechart.png`
  - `notation-hierarchy.png`
  - `notation-real-ring-hierarchy.png`
  - `notation-real-kernel-db-component.png`: 15 nodos y 53 links.
- Las 10 notaciones dibujan sin excepción sobre dos vistas reales del bridge.

## Desvíos (aceptados por el coordinador)
1. El YAML exportado escribe `"type": "state"` entre comillas porque el emisor del backend entrecomilla todas las claves. La e2e acepta las dos formas.
2. Se agregó el control «Qué entra» y la profundidad, como estado local.
3. El dibujo es el SVG estático de `exportSvg`: sin pan ni zoom, solo scroll.
4. La lista de notaciones exportables está fija en el cliente.
5. La vista no toma una query Datalog que esté activa en el grafo.

## Pendientes
- Un foco denso se lee mal; lo cubre la tarea de legibilidad.
- La medida de texto es aproximada.
- El SVG siempre usa el tema claro.
- Las marcas initial y final quedan vacías porque `view-data` no expone semantics.
