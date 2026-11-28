## REFORMULACION

Construir en `prototypes/kimun-web` una vista "document" que (a) liste y filtre documentos del proyecto (`/api/files`, por ruta y tipo: Markdown y código), (b) los lea renderizados con los tramos anclados resaltados según estado (vigente/cambiado/roto) y tooltip con las proposiciones que salen de cada tramo (`/api/anchors?path=`), y (c) ofrezca dos acciones laterales: "Nodos del marcado" (grafo con foco `doc:<ruta>`) y "Que lo genero" (receta y orígenes por bloque de `(preview)`). Incluye `src/services/kimunClient.js`, soporte de view-data para foco `doc:<ruta>` con test en `views_test.cljc`, y una e2e. Fuera: edición de documentos. Resultado observable: e2e que abre un documento, ve un tramo resaltado y abre el grafo lateral; `views_test` cubre el foco. Depende de `task-web-navegacion-por-referencias` y `task-web-vista-de-grafo-por-foco`.

## AMBIGUEDADES

1. "Astryx o markdown simple" — el input no elige renderizador; obliga a inventar la librería y su API de resaltado por líneas.
2. "color por estado vigente/cambiado/roto" — no dice de dónde sale el estado ni su criterio; obliga a inventar el mapeo desde `/api/anchors`.
3. "reutilizar la parte de recetas de CatalogWorkspace" — no aclara si se extrae componente o se duplica; obliga a inventar el alcance del refactor.
4. "soporte en view-data de foco doc:<ruta> si falta" — no define "si falta" ni el glob "todos los nodos at:<ruta>*"; obliga a inventar semántica de matching.
5. "Registrar la vista para doc, anclaje y generated" — no identifica el registro ni el formato de ref "anclaje"; obliga a inventar el contrato.
6. "documento del proyecto temporal" — la e2e no especifica fixture; obliga a inventar su creación.

## DRY-RUN

Lecturas: `DocumentView.jsx`, `kimunClient.js`, `CatalogWorkspace` (recetas), view-data y `views_test.cljc`, endpoints `/api/files`, `/api/anchors`, `(preview)`. Cambios previstos: vista lista+lectura, resaltado por rangos, tooltips, botones laterales, extensión view-data foco `doc:`, registro de vista, e2e. Dependencias: las dos tareas previas ya cerradas (RefLink y grafo por foco). Validaciones futuras: `bb lint`, `views_test`, `npm test`, `npm run build`, `test:e2e` (sin ejecutar).

## FUTURO

Otros nodos entregan `RefLink doc:` y la vista de grafo por foco; el humano decide renderizador, mapeo de estados y alcance del refactor de recetas.
