REFORMULACION

Propósito: implementar la vista web `document` para listar/buscar documentos, leerlos con anclajes resaltados, mostrar proposiciones al pasar el cursor y abrir paneles de grafo/origen. Resultado: `DocumentView.jsx`/`DocumentBrowser`, integración en `kimunClient.js`, soporte de foco `doc:<ruta>` en view-data con test en `views_test.cljc`, y una e2e. Repo: `/home/jp/proyectos/kimun`; frontend en `prototypes/kimun-web`, backend/test en Clojure. Límites: no editar documentos (queda en Autoría); depende de `task-web-navegacion-por-referencias` y `task-web-vista-de-grafo-por-foco`.

AMBIGUEDADES

1. “lista y busca documentos del proyecto (filtro por ruta y tipo, Markdown y codigo)”: no define controles, semántica ni si el filtro es cliente o servidor; obliga a inventar UI y criterio.
2. “tramos anclados resaltados (color por estado vigente/cambiado/roto)”: no fija colores ni prioridad ante solapamientos o estados múltiples; obliga a inventar paleta y regla.
3. “muestra al pasar el cursor que proposiciones salen de cada tramo”: no precisa formato del tooltip ni comportamiento con varias proposiciones; obliga a inventar.
4. “soporte en view-data de foco doc:<ruta> si falta”: “si falta” no define detección ni contrato exacto; obliga a inventar el criterio.
5. “extendido si hace falta”: no concreta la extensión mínima de `tempProject.js`; obliga a inventar fixture.
6. La instrucción pide cold-bundle con “rituales… pills… átomos… archivos”, pero el input solo trae TaskDoc e instrucción; faltan esos artefactos y habría que inventar su contenido.

DRY-RUN

Lecturas: TaskDoc, dependencias, `docs/v2/drafts/diseno-vistas-y-grafo.md` §1/§3.5, vistas/clientes actuales, `CatalogWorkspace`, `e2e/support/tempProject.js`, endpoints `/api/files`, `/api/anchors`, `(preview)` y view-data.

Cambios previstos: crear/ajustar vista y lista; extraer `RecipeOrigins.jsx`; registrar `accepts doc, anchor, generated`; añadir foco `doc:` y test; añadir `markdown-it`; e2e.

Dependencias: salidas de las dos tareas previas, APIs, pod treesitter y npm.

Validaciones futuras: `bb lint`; test `kimun.plugins.views-test`; `npm test && npm run build && npm run test:e2e`. Sin ejecutar.

FUTURO

El ejecutor implementa y corre validaciones; las tareas dependientes aportan registro de vistas y grafo; un humano decide colores, tooltip y aceptación del “Done When”; otro nodo debe aportar rituales, pills, átomos y archivos ausentes.
