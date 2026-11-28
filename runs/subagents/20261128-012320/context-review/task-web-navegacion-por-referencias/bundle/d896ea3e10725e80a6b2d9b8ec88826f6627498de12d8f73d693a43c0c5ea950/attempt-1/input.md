FILE:desk/tasks/task-web-navegacion-por-referencias.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:13Z'
  authority: generated
  via: save_document_payload
id: task-web-navegacion-por-referencias
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-referencias-comunes-entre-vistas
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Web navegacion por referencias

## Rationale

_Explain why this task exists or the business driver behind it._

El dueno no quiere todo en una pantalla: vistas separadas, componibles con flexibilidad y navegables con un lenguaje comun (docs/v2/drafts/diseno-vistas-y-grafo.md §1 y §3.5). Hoy kimun-web tiene cuatro pantallas fijas en App.jsx.

## Goal

_Describe the concrete result this task must produce._

kimun-web navega por referencias: la direccion es #/<vista>/<ref-codificada>, con historial atras/adelante; cualquier vista se abre en el panel actual, al lado (split, hasta 3 paneles redimensionables y cerrables) o en un modal; una paleta Cmd+K busca archivos, terminos y nodos y abre el resultado; un componente RefLink muestra cualquier referencia con su rotulo, origen y estado y ofrece abrir aqui, al lado o en modal; las vistas existentes (IDE, Autoria, Catalogo, Grafo) se registran como vistas abribles con una ref.

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/src/App.jsx, un nuevo src/shell/ (router por hash, registro de vistas, layout de paneles, paleta), src/components/RefLink.jsx, src/services/kimunClient.js (resolveRef), adaptar src/views/*.jsx para recibir {ref, open} en vez de estado global, tests vitest y una e2e nueva e2e/navigation.spec.js. Fuera: las vistas nuevas de grafo, notacion y documentos (otras tareas).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Registro de vistas: {id, title, accepts(kind)->bool, Component}. 2) Router hash: estado = lista de paneles [{view, ref}] serializada en la URL (#/ide/doc%3AREADME.md|graph/RingZeroNamespace), popstate restaura. 3) Layout: paneles en fila con divisores redimensionables, cerrar panel, 'abrir al lado' agrega un panel, modal superpuesto con Esc para cerrar. 4) Paleta Cmd+K/Ctrl+K: busca en /api/files y en los nodos de /api/graph, teclado arriba/abajo/enter; Enter abre en el panel activo y Shift+Enter al lado. 5) RefLink usa resolveRef (con cache) para rotulo, origen (fuente/propio/generado) y estado (vigente/cambiado/roto) como Badge Astryx. 6) Reemplazar la navegacion lateral fija por: paleta + boton de vistas + paneles. 7) Mantener verdes las e2e existentes adaptando selectores si cambian. DECISIONES (preflight-1): URL: '#/' + paneles unidos por '|'; cada panel es '<vista>/<encodeURIComponent(ref)>', y el panel activo va en '?a=<indice>' dentro del hash. El modal no va en la URL. Un cuarto panel reemplaza al ultimo, y el ancho minimo de panel es 280px. Las clases de ref son las de kimun.kernel.ref (term, anchor, doc, files, generated, proposition, relation, view). resolveRef usa GET /api/resolve?ref= (tarea task-referencias-comunes-entre-vistas, ya integrada), con un Map de cache por ref que se vacia despues de cualquier guardado. Origen: source -> fuente, own -> propio, generated -> generado. Estado: resolved -> vigente, changed -> cambiado, missing -> roto. Los terminos salen de los nodos de /api/graph con kind term. Ranking: primero prefijo, despues subcadena, sin distinguir mayusculas. Las e2e existentes son e2e/ide-and-repl.spec.js, e2e/authoring.spec.js y e2e/graph-and-catalog.spec.js.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

## Done When

_Name the observable condition that makes the task complete._

Una e2e abre un archivo con la paleta, lo abre al lado en otra vista, vuelve con atras del navegador y recupera los paneles desde la URL; las tres e2e existentes siguen verdes; npm run build sin errores.

FILE:instruccion
Cold-bundle de la tarea task-web-navegacion-por-referencias: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e

