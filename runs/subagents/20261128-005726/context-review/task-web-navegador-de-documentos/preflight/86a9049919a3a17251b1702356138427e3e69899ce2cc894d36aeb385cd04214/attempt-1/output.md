## REFORMULACION

Encargo: construir en el repo `/home/jp/proyectos/kimun` (backend Clojure + `prototypes/kimun-web` React) una vista "document" de solo lectura que liste/busque documentos del proyecto (Markdown y código), los muestre renderizados con tramos anclados resaltados por estado (vigente/cambiado/roto) y tooltip de proposiciones, y ofrezca "Nodos del marcado" (grafo lateral con foco `doc:<ruta>`) y "Qué lo generó" (receta y orígenes por bloque). Resultado observable: e2e que abre un documento, ve un tramo resaltado y abre un segundo panel de grafo; `views_test` cubre el foco `doc:`. Límites: no se edita el documento (sigue en Autoría); depende de `task-web-navegacion-por-referencias` y `task-web-vista-de-grafo-por-foco`.

## AMBIGUEDADES

1. "Markdown renderizado (Astryx o markdown simple)" frente a "se agrega la dependencia markdown-it": obliga a inventar qué renderer usar y si añadir dependencia.
2. "soporte en view-data de foco doc:<ruta> si falta": no define cómo comprobar que falta; obliga a inventar el criterio de existencia.
3. "para un archivo generado, 'Que lo genero'... origenes por bloque de (preview)": no indica de dónde sale `(preview)`; obliga a inventar API o estructura.
4. "resaltados (color por estado vigente/cambiado/roto)": no fija colores ni tokens; obliga a inventar paleta.
5. "La vista se registra en el registro de vistas de task-web-navegacion-por-referencias": asume contrato no descrito aquí; obliga a inventar su API.
6. "flock... memcap 3 bb lint": el prefijo exacto de ejecución no se explica; obliga a inventar si es literal.

## DRY-RUN

Lecturas hipotéticas: `docs/v2/drafts/diseno-vistas-y-grafo.md` (§1, §3.5), vistas y `kimunClient.js` existentes, view-data y `views_test.cljc`, `CatalogWorkspace`, `e2e/support/tempProject.js`, endpoints `/api/files` y `/api/anchors`. Cambios previstos: `DocumentView.jsx`/`DocumentBrowser`, extracción `RecipeOrigins.jsx`, soporte foco `doc:` en view-data, registro de vista, tests y e2e, dependencia `markdown-it`. Dependencias: las dos tareas previas y las APIs citadas. Validaciones futuras: `bb lint`, test de `kimun.plugins.views-test`, `npm test`, `npm run build` y `npm run test:e2e`.

## FUTURO

Humano decide paleta/UX, aceptación de `markdown-it` y resolución de ambigüedades 2–3. Otros nodos aportan el registro de vistas, el grafo por foco y los contratos de `/api/files`, `/api/anchors` y `(preview)`.
