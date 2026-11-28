---
sldb:
  by: agent
  at: '2026-11-28T00:50:45Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-control-de-conflictos-al-guardar.md
- desk/tasks/task-referencias-comunes-entre-vistas.md
- desk/tasks/task-vistas-como-query-con-jerarquia.md
- desk/tasks/task-notaciones-de-specir-en-kimun.md
- desk/tasks/task-exportar-vista-a-spec-de-specir.md
- desk/tasks/task-web-navegacion-por-referencias.md
- desk/tasks/task-web-vista-de-grafo-por-foco.md
- desk/tasks/task-web-notaciones-migradas-de-graph-ui.md
- desk/tasks/task-web-navegador-de-documentos.md
- desk/tasks/task-web-crear-relacion-desde-el-grafo.md
# List of pill-xxx paths
pills: []
# List of ritual-xxx paths
rituals: []
# DAG phases: id, tasks, integration
phases: []
# e.g., system:sldb
tags: []
---

# sldb-refactor-worktree Board

## Purpose

_Explain what this board routes and why it exists._

Legacy board (`docs/v2/12 §1`: `desk/tasks/Board.md` is not editable by the CLI). It routes the
seven tasks promoted from the deskops drawer; keep it in sync by hand until the desk migrates to a
modeled artifact. The planning-era pills and rituals are in `docs/archive/desk/`.

## Notes

_Add short operational notes about the current routed set._

- External oracle for canonical-bytes [closed] - independent canonical-bytes oracle (`scripts/canon_oracle.py`, `bb oracle`).
- Rewrite the pre-v2 spec2viz specs [closed] - pre-v2 `target-*.yml` retired to `docs/archive/architecture/spec2viz/`.
- Contention test for heads commit! [active] - CAS retry and ConflictSet under concurrent writers (`kimun.kernel.heads`).
- ULID monotonicity and clock adapter [active] - time behind the Clock port in `kimun.kernel.ports`.
- Unreachable objects report and GC groundwork [active] - reshaped by the stable store (`docs/v2/12 §1` (Kernel y store, puntos 1 y 6)).
- Node host parity for the v2 kernel [active] - deferred by decision 14 (drawer/UI); `kimun.host.*` if retaken.
- Test coverage and lint tooling for Babashka [active] - lint done (`bb lint`); coverage and JVM run pending.

## Task Details

_Generated from the task references above._

- Control de conflictos al guardar [draft] - Toda escritura de autoria (save-blocks!, write-file!, declare-add!) acepta el hash sha-256 del contenido leido; si el archivo en disco ya no tiene ese hash falla con el error tipado authoring/conflict sin escribir; el bridge lo responde como HTTP 409 y la vista Autoria muestra el conflicto con un boton Recargar sin perder el texto editado.
- Referencias comunes entre vistas [draft] - Un namespace de anillo 0 kimun.kernel.ref que parsea y renderiza referencias canonicas (term, at:, doc:, files:, generated:, prop:, rel:, view:) segun la tabla de §3.1; graph-db/node-id lo usa; el SDK expone (ref s) y (resolve-ref s) contra la sesion viva; el bridge expone GET /api/resolve?ref=.
- Vistas como query con jerarquia [draft] - Una vista es un dato {:focus ref :depth n :direction :out|:in|:both :relations [..] :types [..]} o {:query datalog} o {:hierarchy prefijo}; (view-data spec) devuelve el subgrafo con nodos y aristas tipados, cada nodo con :parent segun la jerarquia por puntos de sus tipos o terminos y cada arista con los ancestros de su relacion; las vistas se pueden declarar en kimun/*.clj con (def-view nombre "doc" spec) y listar con (views).
- Notaciones de specIR en kimun [draft] - kimun resuelve una vista (salida de view-data) con una notacion y devuelve el JSON de notation-contract.md §11 (spec, title, diagram_type, notation, level, layout, nodes con glyph/shape/function/label/label_style/keyword/compartments/markers, links con relation/draw/line/source_end/target_end/label/order, fragments, skipped); las ocho notaciones builtin de spec2viz quedan portadas a EDN y se agregan mindmap y hierarchy.
- Exportar vista a spec de specIR [draft] - (view->spec spec-o-vista notacion) produce el spec YAML de specIR (id, title, type, version, data) para los tipos state, class, component y activity a partir de la vista resuelta, y el comando kimun view export --view <nombre-o-spec-edn> --notation <n> --out <archivo.yml> lo escribe; el YAML pasa sldb notations validate.
- Web navegacion por referencias [draft] - kimun-web navega por referencias: la direccion es #/<vista>/<ref-codificada>, con historial atras/adelante; cualquier vista se abre en el panel actual, al lado (split, hasta 3 paneles redimensionables y cerrables) o en un modal; una paleta Cmd+K busca archivos, terminos y nodos y abre el resultado; un componente RefLink muestra cualquier referencia con su rotulo, origen y estado y ofrece abrir aqui, al lado o en modal; las vistas existentes (IDE, Autoria, Catalogo, Grafo) se registran como vistas abribles con una ref.
- Web vista de grafo por foco [draft] - Una vista 'graph' que recibe una ref (foco) o una vista declarada, pide /api/view y dibuja con React Flow los nodos agrupados por :parent (nodos compuestos), con controles de profundidad, direccion, filtro de relaciones y tipos, y un campo de query Datalog; clic en nodo selecciona y muestra RefLink con acciones abrir aqui/al lado; doble clic re-centra el foco.
- Web notaciones migradas de graph_ui [draft] - kimun-web incorpora los modulos de dibujo de notaciones de graph_ui (notation.mjs, notation-layout.mjs, notation-svg.mjs, notation-style.mjs, notation-draw.mjs, notation-swimlanes.mjs, notation-deployment.mjs y notation.css) y una vista 'notation' que dibuja la salida de /api/view con la notacion elegida (selector con las diez de /api/notations), con descarga del spec YAML de specIR (/api/view/export) y del SVG.
- Web navegador de documentos [draft] - Una vista 'document' que lista y busca documentos del proyecto (filtro por ruta y tipo, Markdown y codigo), los lee renderizados con los tramos anclados resaltados (color por estado vigente/cambiado/roto), muestra al pasar el cursor que proposiciones salen de cada tramo, y ofrece 'Nodos del marcado' (abre al lado el grafo con foco en doc:<ruta>) y, para un archivo generado, 'Que lo genero' (abre al lado la receta y los origenes por bloque de (preview)).
- Web crear relacion desde el grafo [draft] - En la vista de grafo se seleccionan dos nodos (o se arrastra de uno a otro) y se declara una proposicion (R A B) con un nombre de relacion libre (autocompleta las existentes; si es nueva pide su docstring y se declara con relation); se escribe con declare-add! en el archivo kimun/*.clj elegido (por defecto kimun/notas.clj), con el hash esperado de ese archivo, y el grafo se refresca.
