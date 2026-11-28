FILE:desk/tasks/task-web-navegador-de-documentos.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:17Z'
  authority: generated
  via: save_document_payload
id: task-web-navegador-de-documentos
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-web-navegacion-por-referencias
- task-web-vista-de-grafo-por-foco
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Web navegador de documentos

## Rationale

_Explain why this task exists or the business driver behind it._

Navegar por documentos es 'muy importante' para el dueno, igual que ver los nodos que salen del marcado de un documento resaltado o la estructura que genero otro (docs/v2/drafts/diseno-vistas-y-grafo.md §1 y §3.5).

## Goal

_Describe the concrete result this task must produce._

Una vista 'document' que lista y busca documentos del proyecto (filtro por ruta y tipo, Markdown y codigo), los lee renderizados con los tramos anclados resaltados (color por estado vigente/cambiado/roto), muestra al pasar el cursor que proposiciones salen de cada tramo, y ofrece 'Nodos del marcado' (abre al lado el grafo con foco en doc:<ruta>) y, para un archivo generado, 'Que lo genero' (abre al lado la receta y los origenes por bloque de (preview)).

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/src/views/DocumentView.jsx y DocumentBrowser (o una sola vista con lista + lectura), render Markdown con los rangos de anclaje (lineas de /api/anchors), src/services/kimunClient.js, soporte en view-data de foco doc:<ruta> si falta (nodos anclados en ese archivo y sus vecinos) con su test en test/kimun/plugins/views_test.cljc, una e2e. Fuera: editar el documento (sigue en Autoria).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Lista: /api/files con filtro, agrupada por carpeta, cada item RefLink doc:. 2) Lectura: Markdown renderizado (Astryx o markdown simple) y codigo con CodeBlock; resaltar los rangos de lineas de cada anclaje resuelto de /api/anchors?path=; tooltip con las proposiciones (about-path). 3) 'Nodos del marcado' -> open al lado graph con ref doc:<ruta>; view-data con foco doc: toma todos los nodos at:<ruta>* y su vecindad 1. 4) 'Que lo genero' cuando la ref es generated: o el archivo aparece en (preview): abrir al lado la lista de bloques con origen (reutilizar la parte de recetas de CatalogWorkspace). 5) Registrar la vista para doc, anclaje y generated. DECISIONES (preflight-1): Markdown: se agrega la dependencia markdown-it y se renderiza cada bloque de decompose-doc, que trae rango de lineas; un bloque que solapa un anclaje queda resaltado. El codigo usa el CodeBlock con lineas resaltadas, como el IDE. Estado: el :status de cada anclaje de /api/anchors (resolved -> vigente, changed -> cambiado, missing -> roto). La parte de recetas de CatalogWorkspace se extrae a src/components/RecipeOrigins.jsx y la usan las dos vistas. Foco doc:<ruta> en view-data: los nodos de clase anchor cuya ruta es exactamente <ruta>, mas sus vecinos a distancia 1. La vista se registra en el registro de vistas de task-web-navegacion-por-referencias con accepts doc, anchor y generated. La e2e usa e2e/support/tempProject.js (docs/guia.md y kimun/*.clj), extendido si hace falta.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Una e2e abre un documento del proyecto temporal, ve un tramo resaltado, pulsa 'Nodos del marcado' y aparece un segundo panel de grafo con los nodos anclados; views_test cubre el foco doc:.

FILE:instruccion
Cold-bundle de la tarea task-web-navegador-de-documentos: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

