# Aplicar Astryx y mostrar código

Prototipo de `prototypes/kimun-web` con tokens visuales adaptados de SLDB Surface, una vista de
código Clojure modular y un anclaje de rango fijo conectado a Anchorings y Composiciones. No se
hizo commit ni se tocaron `desk/`, `main` ni los archivos propios del grafo (`src/graph.js`,
`GraphPane.jsx`, `toFlowElements`/React Flow).

## Cambios

### Tokens y superficie Astryx

- `src/styles/tokens.css`: adaptación local de
  `/mnt/ssd/proyectos/SLDB_1/sldb/surface/src/styles/paper-tokens.css` (leído como referencia de
  solo lectura). Define papel, piedra, tinta, filetes, radios 0–2px, familias tipográficas y
  colores de código. No importa ninguna ruta fuera del repositorio.
- `src/style.css`: importa `./styles/tokens.css` y mapea las variables existentes (`--ink`,
  `--accent`, `--line`, etc.) a los tokens. El shell usa una barra superior compacta de 44px,
  superficies monocromáticas, filetes de 1px y tipografía monoespaciada para la chrome del IDE.
  Se conservaron los nombres de clases, ids y selectores que usan la demo y sus pruebas.

### Código Clojure modular

- `src/code/clojureHighlight.js`: módulo puro sin DOM. Expone `tokenizeClojure`,
  `tokenizeClojureLines`, `splitSourceLines`, `highlightedLines`, `highlightClojure`,
  `isLineHighlighted`, `lineNumbers` y `lineRangeText`. Reconoce comentarios, strings
  multilínea, caracteres, keywords, números, literales, delimitadores, prefijos de lector y
  símbolos. Los rangos son inclusivos, base 1 y se recortan al total de líneas.
- `src/components/CodeViewer.jsx`: componente React de solo lectura con cabecera, numeración,
  tokens y rango resaltado. No conoce el modelo de documentos ni el estado de navegación.
- `src/components/DocumentPane.jsx`: para rutas `.clj` muestra `CodeViewer` en la pestaña
  Documento, oculta las herramientas de formato y deja la fuente en solo lectura. Para Markdown
  conserva el editor ProseMirror existente.

### Demo, anclaje y composición

- `src/demo.js`: nuevo documento `codigo` en `src/kimun/demo.clj` (26 líneas) y tipo/grupo
  `Código`.
- `src/projections.js`: regla `codigo-ruta-segura` con rango fijo `[11, 16]` y receta
  `referencia-de-codigo` con el bloque `Ruta segura en Clojure`. Las reglas de código construyen
  candidatos directamente desde las líneas, sin pasar el `.clj` por el tokenizador Markdown.
- `src/workbench.js`: Anchorings renderiza la fuente Clojure con tokens y conserva el resaltado
  de las líneas del rango; Composiciones muestra el fragmento de código y su botón
  **Ver anclaje** vuelve al origen `.clj`.

### Pruebas

- `src/code/__tests__/clojureHighlight.test.js`: 10 pruebas sobre tokens Clojure, multilínea,
  CRLF, numeración y rangos `[start, end]`.
- `e2e/code-view.spec.js`: abre **Código de Kimun**, verifica sintaxis y números de línea en
  Documento, comprueba las seis líneas seleccionadas en Anchorings y vuelve al anclaje desde
  **Referencia de código** en Composiciones.
- `README.md`: actualiza el inventario y el recorrido de la demo.

## Verificación

Entorno: Node v22.23.4, npm 10.9.9.

### Vitest

```text
$ npm test

 Test Files  3 passed (3)
      Tests  23 passed (23)
```

Incluye las dos suites previas (`navigationMachine` y `workspaceStore`) sin cambios de
comportamiento.

### Build

```text
$ npm run build

vite v7.2.2 building client environment for production...
✓ 131 modules transformed.
dist/assets/index-Ccmybwnj.css   34.52 kB │ gzip:   7.76 kB
dist/assets/index-QHYD71w7.js   661.70 kB │ gzip: 218.84 kB
✓ built in 7.84s
```

Se conserva el aviso de Vite por el tamaño del bundle, ya presente antes de este corte.

### Playwright

```text
$ npm run test:e2e

Running 3 tests using 2 workers
  ✓  navigation.spec.js › opens a document, follows a link, opens a composition and returns to the source anchor
  ✓  code-view.spec.js › shows the Clojure document with syntax, highlights its anchor range and jumps back from a composition
  ✓  navigation.spec.js › keeps drafts and versions under the legacy kimun:demo:2 keys across a reload

  3 passed (6.4s)
```

El servidor de prueba se levantó en el puerto **46215** con host `127.0.0.2`, porque otro worktree
tenía ocupado `127.0.0.1:46215`; `playwright.config.js` se restauró después y no quedó modificado.

## Evidencia

- `runs/subagents/2026-11-25-astryx-codigo/vitest.txt`
- `runs/subagents/2026-11-25-astryx-codigo/build.txt`
- `runs/subagents/2026-11-25-astryx-codigo/playwright.txt`

## Pendiente

Este corte es solo prototipo y reporte. No hay commit, cierre de tarea ni cambios en el desk.

## Validación combinada con React Flow

Después de rebasar sobre el cierre de React Flow, el nodo `codigo` se verificó en el
grafo con los ocho documentos anteriores y las doce aristas originales. Se actualizaron
las expectativas del grafo completo a nueve nodos.

- `npm ci`: 125 paquetes instalados desde el lockfile.
- `npm test`: 37 pruebas en 6 archivos.
- `npm run build`: 153 módulos, con los avisos de tamaño y directiva `use client` de React Flow.
- `npm run test:e2e`: 7 recorridos Chromium, incluidos navegación, historial, grafo y código.

Los archivos de salida de esta carpeta corresponden a la corrida combinada.
