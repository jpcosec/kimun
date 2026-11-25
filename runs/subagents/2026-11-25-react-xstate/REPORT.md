# Navegación web en React y XState

Se migró el shell de `prototypes/kimun-web` a React y XState sin cambiar el canvas ni el
comportamiento de los workbenches. No se hizo commit ni se tocó `desk/` ni `main`.

## Cambios

- `src/state/navigationMachine.js`: máquina XState v5 pura, sin DOM, con `selectedNodeId`,
  `workspaceView` (`graph|anchors|compositions`), `documentTab` (`document|markdown|history`),
  `activeAnchorId`, `activeRecipeId`, `sidebarOpen` y `mobileView`. Incluye eventos para explorer,
  enlace interno, composición y vuelta al anclaje de origen, y lectura de `location.hash`.
- `src/storage/workspaceStore.js`: adaptador de `localStorage` con las claves exactas
  `kimun:demo:2:<id>:draft` y `kimun:demo:2:<id>:versions`; conserva el formato de versiones,
  el fallback de la demo y el uso opcional de `navigator.locks`.
- `src/components/`: `AppShell`, `ExplorerSidebar`, `GraphPane`, `DocumentPane`,
  `ProseMirrorHost`, `HistoryPanel`, `AnchorsWorkbench`, `CompositionsWorkbench`, `LinkDialog`
  e `Icon`. `ProseMirrorHost.jsx` es el único punto que monta `src/editor.js`.
- `src/App.jsx` y `src/main.jsx`: shell React conectado al actor XState, sincronizado con
  `location.hash`.
- Se retiraron `src/app.js` y `src/layout.js`, ya sin consumidores.
- `src/workbench.js` conserva sus renderizadores imperativos; sólo se añadió lectura dinámica de
  documentos y callbacks para reflejar anclaje/receta seleccionados en la máquina.
- `src/graph.js` quedó intacto y se sigue montando una sola vez desde `GraphPane`.
- Configuración: Vitest con jsdom (`vitest.config.js`), transformación JSX automática
  (`vite.config.js`) y Playwright con servidor Vite propio en el puerto 46214
  (`playwright.config.js`, `e2e/navigation.spec.js`).

## Verificación

Entorno: Node v22.23.4, npm 10.9.9.

### Vitest

```text
$ npm test

> kimun-grafo@0.1.0 test
> vitest run

 RUN  v5.1.1 /tmp/kimun-react-xstate-wt/prototypes/kimun-web

 Test Files  2 passed (2)
      Tests  14 passed (14)
   Start at  02:58:07
   Duration  696ms (environment 92%, import 3%, tests 3%, transform 2%, worker 1%)
```

Cubre transiciones explorer/enlace/composición→anclaje, pestañas, sidebar, móvil, ids inválidos,
lectura de hash, borradores/versiones preexistentes bajo `kimun:demo:2:*`, commit y recarga.

### Build

```text
$ npm run build

> kimun-grafo@0.1.0 build
> vite build

vite v7.3.8 building client environment for production...
transforming...
✓ 129 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.62 kB │ gzip:   0.37 kB
dist/assets/index-CKTKP7ze.css   27.28 kB │ gzip:   6.42 kB
dist/assets/index-BsfV14xw.js   654.90 kB │ gzip: 216.45 kB

(!) Some chunks are larger than 500 kB after minification. Consider:
- Using dynamic import() to code-split the application for build performance.
✓ built in 1.92s
```

### Playwright

```text
$ npm run test:e2e

> kimun-grafo@0.1.0 test:e2e
> playwright test

Running 2 tests using 1 worker

  ✓  1 [chromium] › e2e/navigation.spec.js:3:1 › opens a document, follows a link, opens a composition and returns to the source anchor (913ms)
  ✓  2 [chromium] › e2e/navigation.spec.js:35:1 › keeps drafts and versions under the legacy kimun:demo:2 keys across a reload (1.2s)

  2 passed (3.1s)
```

El primer recorrido abre **Versiones** desde el explorador, sigue el enlace interno a
**Flujo de trabajo**, abre la receta **Guía de trabajo**, pulsa **Ver anclaje** en **Cómo restaurar
una versión** y comprueba que vuelve a **Anchorings** con **Restauración** seleccionada y la fuente
`decisiones/versiones.md`.

El segundo edita la pestaña Markdown, verifica `kimun:demo:2:versiones:draft`, recarga, guarda una
versión, verifica `kimun:demo:2:versiones:versions` y recarga el historial.

## Archivos de evidencia

- `runs/subagents/2026-11-25-react-xstate/vitest.txt`
- `runs/subagents/2026-11-25-react-xstate/build.txt`
- `runs/subagents/2026-11-25-react-xstate/playwright.txt`
