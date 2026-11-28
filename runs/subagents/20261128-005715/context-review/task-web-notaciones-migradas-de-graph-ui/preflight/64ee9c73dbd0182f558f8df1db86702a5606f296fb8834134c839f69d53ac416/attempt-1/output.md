# REFORMULACION

**Propósito:** migrar (no rehacer) los módulos puros de dibujo de notaciones de graph_ui a kimun-web, exponiéndolos en una vista web.

**Resultado:** `prototypes/kimun-web/src/notation/` con copias de `notation.mjs`, `notation-layout.mjs`, `notation-svg.mjs`, `notation-style.mjs`, `notation-draw.mjs`, `notation-swimlanes.mjs`, `notation-deployment.mjs` y `notation.css` (origen anotado en cabecera); sus tests portados a vitest; `src/views/NotationView.jsx`; métodos `notations()`, `renderView(spec, notation)`, `exportSpec(spec, notation)` en `src/services/kimunClient.js`; botón "Ver como notación" en GraphView; una e2e `e2e/notation.spec.js` con dos tests (statechart, hierarchy).

**Repo:** kimun (`/home/jp/proyectos/kimun`), subproyecto `prototypes/kimun-web`.

**Límites:** dentro lo listado en Scope; fuera "editar diagramas". Solo adaptar imports al copiar. elkjs como dependencia npm con `elk.bundled.js`, sin worker de vendor.

# AMBIGUEDADES

1. "el boton 'Ver como notacion' en GraphView" — no indica ubicación visual ni si navega por ruta; obliga a inventar el mecanismo de navegación y la ruta de NotationView.
2. "una e2e abre una vista con notacion statechart y otra con hierarchy" — no define datos de fixtures ni cómo se sirve `/api/view`; obliga a inventar el montaje del test.
3. "error notation/*" — no define el formato exacto del código; obliga a inventar el patrón de error.
4. "con la notacion elegida (selector con las diez de /api/notations)" — no indica qué campo (`id` o `title`) se muestra ni la selección por defecto; obliga a inventar la UI del selector.
5. "resolver dependencias (elkjs ya o agregarlo)" — sin versión ni punto de entrada definitivo (aunque la decisión fija `elk.bundled.js`); obliga a inventar la versión.
6. "sus tests portados a vitest" — no fija la ruta destino en kimun-web; obliga a inventar ubicación de los tests.

# DRY-RUN

**Lecturas:** módulos `notation/*.mjs` y CSS de graph_ui; `tests/mindmap-notation*.test.mjs` (tres archivos); `notation-view.js`; `diseno-vistas-y-grafo.md §1 y §3.3`; `GraphView`, `kimunClient.js`, configuración vitest/e2e de kimun-web.

**Cambios previstos:** copiar módulos y CSS; adaptar imports; portar tres tests sin cambiar aserciones; crear `NotationView`; añadir métodos al cliente; botón en GraphView; e2e; dependencia elkjs.

**Dependencias:** `task-notaciones-de-specir-en-kimun`, `task-web-vista-de-grafo-por-foco`, `task-exportar-vista-a-spec-de-specir`; endpoints `/api/view`, `/api/notations`, `/api/view/export`.

**Validaciones futuras:** `npm test`, `npm run build`, `test:e2e` con `KIMUN_POD=.../pod-kimun-treesitter`.

# FUTURO

Otro nodo/humano debe: confirmar la ruta de NotationView y el montaje de fixtures e2e; proveer los endpoints dependientes; aprobar la copia de módulos y la versión de elkjs; decidir el estilo del selector.
