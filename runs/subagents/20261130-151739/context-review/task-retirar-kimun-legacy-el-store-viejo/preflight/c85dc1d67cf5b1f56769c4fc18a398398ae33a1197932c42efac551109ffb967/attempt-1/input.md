FILE:desk/tasks/task-retirar-kimun-legacy-el-store-viejo.md
---
sldb:
  by: agent
  at: '2026-11-30T15:17:32Z'
  authority: generated
  via: save_document_payload
id: task-retirar-kimun-legacy-el-store-viejo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl
pills: []
files: []
pointers: []
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-retire-the-previous-store-once-declarations-replace-it.md
---

# Retirar kimun.legacy, el store viejo

## Rationale

_Explain why this task exists or the business driver behind it._

Respuesta del dueño 12 (docs/v2/drafts/decisiones-pendientes.md): el store viejo sale cuando exista la proyección clase más forma, que entra con la tarea anterior. El plan aprobado dice «Nada se borra hasta que su reemplazo corre; entonces se borra entero» y que rehacer git queda diferido (AGENTS.md, Direction). El mapa de qué reemplaza a qué está en docs/v2/drafts/diseno-kernel-en-modulos.md §5 y en el diseño del modelo semántico §5.8 punto 3. El intento del 2026-11-16 está en el drawer (desk/drawer/tasks/task-retire-the-previous-store-once-declarations-replace-it.md) y su revisión rechazada en desk/reviews/task-retire-the-previous-store-once-declarations-replace-it/preflight-1.md.

## Goal

_Describe the concrete result this task must produce._

src/kimun/legacy/ y test/kimun/legacy/ dejan de existir: el registro archivo -> documento -> modelo es (isa (files …) Clase), los descriptores son clase + forma + proyección, fields set es escribir la proyección, y lo que rehace git (revisiones, planes, árbol de rutas, huellas por archivo, índices, cachés del store) se borra con sus pruebas; los grupos de la CLI y las rutas HTTP que vivían solo sobre el store se quitan o se recablean según la lista de abajo; check_rings queda sin el módulo legacy y pending-crossings solo con la entrada de kimun.kernel.base.canon.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Se borran enteros: src/kimun/legacy/** (kernel.{store, revision, mmap, route, route-tree, plan, node, edge, tree, anchor}, host.{fs-store, store-cache}, surface.{store-io, docs, fields, sections, semantic, diagnostics, changes, heartbeat, signals}, surface.models.store, surface.markdown.plan, surface.index.*, graph.{edges, store, export}) y test/kimun/legacy/**; src/kimun/face/cli/store.cljc y src/kimun/face/cli/linked.cljc si después del cambio ningún namespace de src/ ni test/ los requiere (se comprueba con grep); las pruebas de test/kimun/face/cli/ que solo prueban comandos quitados. (B) CLI, se quitan (con su texto en la ayuda de kimun.face.cli.main y en README.md): stores init, check, verify, show, update, reconcile, link, unlink, links; el grupo docs entero (ingest, update, render, list, create, track, untrack, delete, show, recover, compose); el grupo models entero (define, field-add, field-remove, template, list, show, history, check); find; corpus; rebuild-indexes; edges; predicates; el grupo graph de la CLI (get, list, query, neighborhood, path, cycles, order, components, central, isolated, similar, snapshot, export, ingest-sldb), sin ningún envoltorio nuevo: las operaciones graph-data, graph-cycles, graph-neighborhood y graph-central del SDK sobre la sesión siguen como están; sections; semantic; fields schema y fields query; include build e include status. (C) CLI, se recablean sin store: stores changed y stores seen (git y .kimun/seen.edn; lo que hoy da kimun.legacy.surface.changes/since se calcula con las marcas y anclas del kernel, kimun.kernel.anchoring); stores sense, stores health y stores heartbeat sobre Sostén: sense = una observación {:certainty (certainty) :consequences (consequences) :changed <stores changed>}; health = ok si ningún nodo está :loose ni :moved, degraded con la lista si los hay, needs-human si alguna ancla no se resuelve; heartbeat = sense repetido en NDJSON con --interval y --beats como hoy; fields get DOC CAMPO y fields set DOC CAMPO VALOR sobre la proyección (DOC = ruta de un archivo ligado por isa files; set = write-projection!); extract, render y validate aceptan MODEL = una ruta que termina en .edn (se lee el archivo como hoy) o, si no termina en .edn, el nombre de una def-projection de la sesión (si no existe, :cli/unknown-model), sin buscar modelos en el store; include check, include gitignore e include hook siguen y ya no abren un store (include check comprueba kimun.include.edn y lo que declara contra git, sin construir .kimun/). Las salidas JSON de los recableados conservan sus claves de primer nivel cuando el dato existe; lo que cambia lo lista el ejecutor en runs/subagents/2026-11-30-task-retirar-legacy/output-changes.txt (comando, clave, antes, después). (D) HTTP (kimun.face.http.routes y views): se quitan estas rutas: /stores, /stores/check y /stores/links; /docs (GET y POST), /docs/render, /docs/create, /docs/track, /docs/untrack; /document, /document/ir, /document/segments; /extract/segments; /sections; /find; /edges, /edges/node, /edges/nodes; /graph/cycles, /graph/components, /graph/central, /graph/isolated, /graph/neighborhood, /graph/path; /corpus/rank; /similar; /models, /models/detail, /models/fields-add, /models/fields-remove, /models/validate, /models/define, /models/template-edit. Se conservan recableadas: /stores/sense y /stores/health (sobre los comandos de (C)), /fields (fields get sobre la proyección), /extract y /render (con la regla de MODEL de (C)). Todas las demás rutas siguen igual. La cara web de prototypes/kimun-web usa el bridge (/api/*) y su suite tiene que seguir pasando. (E) Lo demás que nombra kimun.legacy: kimun.kernel.ports.lazy y kimun.kernel.ports.treesitter (solo docstrings), kimun.face.cli.compose, kimun.face.cli.commands.direct, test/kimun/test_util.cljc, test/kimun/kernel/base/canon_test.cljc, test/kimun/lib/markdown/roundtrip_test.cljc, test/kimun/lib/models/{compile,selector}_test.cljc, test/kimun/lib/views/graph_test.cljc y test/kimun/lint_test.cljc se ajustan para no requerirlo; si una prueba de canon u oráculo usaba datos del store viejo, se conserva el dato como fixture en test/fixtures/ y el oráculo sigue cubriéndolo. (F) scripts/check_rings.clj: sin "legacy" en module-of, module-prefix, external-libs ni kimun-violation?; pending-crossings = {"kimun.kernel.base.canon" #{"kimun.kernel.ports.core"}} y nada más. (G) kimun.include.edn: se quita :store y lo que solo servía para construir el store; include check sigue limpio. (H) Docs: AGENTS.md (párrafo Layers and the desk: kimun ya no tiene store estable), README.md (uso de la CLI), docs/v2/drafts/diseno-kernel-en-modulos.md §5 (nota fechada: retirado), docs/v2/05-estado.md (decisión fechada) y docs/v2/drafts/decisiones-pendientes.md no (lo actualiza el coordinador). El drawer task-retire-the-previous-store-once-declarations-replace-it se borra a mano al cerrar (lo reemplaza esta tarea). FUERA: cambiar deskops, cambiar el formato de .kimun/seen.edn, reemplazar lo que rehace git por algo propio, agregar comandos nuevos fuera de los recableados.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-legacy, rama refactor/retire-legacy, desde main con la tarea de proyección de documentos ya integrada. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Antes de borrar, se guarda en la evidencia la salida de bin/kimun declare anchors, stores changed, stores seen, stores health y la lista de comandos de --help. Orden, con bb lint y las pruebas de lo tocado verdes después de cada paso: (1) recablear (C) y sus pruebas; (2) recablear include sin store; (3) quitar comandos y rutas de (B) y (D) con sus pruebas; (4) borrar src/kimun/legacy y test/kimun/legacy y ajustar (E); (5) check_rings, kimun.include.edn y docs. Nunca git stash (AGENTS.md). Ejecutar las pruebas cambiadas junto con unos veinte namespaces más antes de reportar. Evidencia en runs/subagents/2026-11-30-task-retirar-legacy/: antes/después de declare anchors (idénticos), de --help, de stores changed/seen/health, la lista de archivos y pruebas borrados con su conteo, y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; idéntico antes y después)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- test ! -e src/kimun/legacy && test ! -e test/kimun/legacy && ! grep -rn "kimun.legacy" src test scripts
- bb lint (pending-crossings solo con kimun.kernel.base.canon)

## Done When

_Name the observable condition that makes the task complete._

No existe kimun.legacy ni sus pruebas; los comandos y rutas de la lista se quitaron o se recablearon sobre la sesión, Sostén y la proyección; check_rings sin módulo legacy y pending-crossings solo con base.canon; declare anchors idéntico; suite, oráculo, include check y suite web en verde; evidencia en runs/subagents/2026-11-30-task-retirar-legacy/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-retirar-kimun-legacy-el-store-viejo: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

