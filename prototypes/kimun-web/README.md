# Prototipo web de Kimun

Demo autocontenida del grafo de documentos, el editor Markdown con ProseMirror, la vista de
**Anchorings** y la vista de **Composiciones**. Incluye nueve documentos de ejemplo —uno de ellos
Clojure—, once selectores de anclaje y cuatro recetas. Los borradores y el historial de la demo se
guardan en el navegador.

## Ejecutar

Desde la raíz del repositorio, con Node.js 20.19+ en la línea 20 o 22.12+:

```sh
cd prototypes/kimun-web
npm ci
npm run dev
```

Vite muestra la dirección local. Para generar el sitio estático, ejecuta `npm run build` desde
esta carpeta. La salida queda en `dist/`.

## Pruebas

```sh
npm test          # Vitest: navigationMachine, workspaceStore y clojureHighlight
npm run test:e2e  # Playwright: recorrido de navegación, persistencia y vista de código
```

La navegación vive en `src/state/navigationMachine.js` (XState v5, sin DOM) y el shell React en
`src/components/`. `src/storage/workspaceStore.js` conserva las claves `kimun:demo:2:<id>:draft`
y `kimun:demo:2:<id>:versions` que usaba el prototipo anterior. `src/components/ProseMirrorHost.jsx`
es el único punto que monta el editor de `src/editor.js`.

## Recorrido

1. Abre **Versiones** desde el grafo y edita el párrafo de **Restauración**.
2. En **Anchorings**, inspecciona la captura y su estado.
3. Abre **Guía de trabajo** para ver el texto compuesto y su Markdown.
4. Desde el bloque **Cómo restaurar una versión**, vuelve al anclaje de origen.
5. Abre **Código de Kimun** para ver el `.clj` con sintaxis, numeración y el rango de
   **Ruta segura** resaltado; desde **Referencia de código** vuelve a ese anclaje.

Los documentos, selectores y recetas se definen en `src/demo.js` y `src/projections.js`.
El prototipo ejecuta sus propias capturas y composiciones en JavaScript sobre los datos de demo.
