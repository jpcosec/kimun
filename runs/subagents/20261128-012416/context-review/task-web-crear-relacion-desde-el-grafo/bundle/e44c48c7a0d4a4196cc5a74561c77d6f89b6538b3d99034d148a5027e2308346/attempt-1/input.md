FILE:desk/tasks/task-web-crear-relacion-desde-el-grafo.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:19Z'
  authority: generated
  via: save_document_payload
id: task-web-crear-relacion-desde-el-grafo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-control-de-conflictos-al-guardar
- task-web-vista-de-grafo-por-foco
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Web crear relacion desde el grafo

## Rationale

_Explain why this task exists or the business driver behind it._

Registrar lo que uno entendio tiene que costar casi lo mismo que subrayar, y las relaciones se declaran libremente (docs/v2/drafts/diseno-vistas-y-grafo.md §2 y §1, punto 2). Editar diagramas completos queda para despues; crear una relacion entre dos nodos es el primer paso.

## Goal

_Describe the concrete result this task must produce._

En la vista de grafo se seleccionan dos nodos (o se arrastra de uno a otro) y se declara una proposicion (R A B) con un nombre de relacion libre (autocompleta las existentes; si es nueva pide su docstring y se declara con relation); se escribe con declare-add! en el archivo kimun/*.clj elegido (por defecto kimun/notas.clj), con el hash esperado de ese archivo, y el grafo se refresca.

## Scope

_State what is in scope and what is out of scope._

Dentro: prototypes/kimun-web/src/views/GraphView.jsx, un dialogo src/components/RelationDialog.jsx, src/services/kimunClient.js, prototypes/kimun-web/bridge/server.py solo si falta pasar expected_hash a /api/author/declare, tests vitest del armado de la forma y una e2e. Fuera: borrar o editar proposiciones existentes.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Modo conectar en React Flow (onConnect) o seleccionar dos nodos y boton 'Relacionar'. 2) Dialogo: relacion (combobox con las de /api/graph o (relations)), docstring si es nueva, archivo destino. 3) Armar las formas: si la relacion es nueva, primero (relation nombre "doc"); luego (nombre A B) con A y B como simbolo si son terminos o (at "ruta" loc...) si son anclajes; enviarlas con declare-add! y expected_hash (de decompose-doc del archivo destino, o vacio si no existe). 4) Ante 409 mostrar conflicto y recargar. 5) Refrescar view-data. DECISIONES (preflight-1): Basta con conectar arrastrando (onConnect). Un termino se escribe como simbolo con su nombre; un anclaje at:<ruta>#[loc..] se escribe (at "<ruta>" loc1 loc2 ..) con los mapas del localizador en EDN; otras clases no se pueden conectar y el dialogo lo dice. El destino es un campo de texto con defecto kimun/notas.clj, validado contra kimun/*.clj. expected_hash se omite si el archivo no existe; si existe sale de content_hash de GET /api/author/document. Ante un 409 el dialogo sigue abierto con el aviso y un boton Recargar que vuelve a pedir el hash. Las relaciones existentes salen de POST /api/eval con (relations) en solo lectura, mas las presentes en la vista.

## Validation

_List the checks required before this task can close._

- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

## Done When

_Name the observable condition that makes the task complete._

Una e2e en un proyecto temporal conecta dos terminos con una relacion nueva, el archivo kimun/notas.clj contiene la relation y la proposicion, y la arista aparece en el grafo.

FILE:instruccion
Cold-bundle de la tarea task-web-crear-relacion-desde-el-grafo: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- cd prototypes/kimun-web && npm test && npm run build && KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

