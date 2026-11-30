FILE:desk/tasks/task-namespaces-por-modulo-y-regla-en-check-rings.md
---
sldb:
  by: agent
  at: '2026-11-30T03:11:00Z'
  authority: generated
  via: save_document_payload
id: task-namespaces-por-modulo-y-regla-en-check-rings
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-cortar-los-cruces-de-modulo-antes-de-mover
pills: []
files: []
pointers: []
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Namespaces por modulo y regla en check-rings

## Rationale

_Explain why this task exists or the business driver behind it._

Los anillos de kimun son capas por tecnologia y no los ocho modulos del spec de sldb, objetivo de docs/v2/principios.md. docs/v2/drafts/diseno-kernel-en-modulos.md §3 fija el mapa namespace -> modulo, las reglas de dependencia y la cuarentena del store viejo en kimun.legacy.

## Goal

_Describe the concrete result this task must produce._

Cada namespace de src/ vive bajo el prefijo de su modulo segun §3 (kimun.kernel.{base, ports, graph, query, trees, anchoring, projection, support}, kimun.lib.*, kimun.legacy.*, kimun.ops.*, kimun.face.*) y scripts/check_rings.clj hace cumplir las reglas de dependencia de §3, con la deuda de legacy escrita como lista que solo puede achicarse.

## Scope

_State what is in scope and what is out of scope._

Dentro: mover archivos y renombrar namespaces de src/ y test/ segun la tabla de §3 (incluye kimun.plugins.write-seen -> kimun.kernel.projection.write, creado por la tarea anterior); actualizar requires, requiring-resolve, bb.edn, scripts/, bin/, resources/ y strings con nombres de namespace; reescribir rings en check_rings.clj con las reglas de §3 (kernel por modulo, lib, legacy, ops, face), la regla de def mutable para todo kernel menos ports, y un mapa pending-legacy-crossings para todo require de kimun.legacy desde fuera de face y ops; poner al dia las anclas de kimun/*.clj que apuntan a rutas o namespaces movidos; poner al dia AGENTS.md, README.md (rutas de namespaces), docs/v2/03-estandares-de-codigo.md §1 y docs/v2/principios.md (Decisiones: El kernel en modulos). Fuera: cambiar comportamiento, nombres de comandos CLI o de herramientas MCP; reordenar el interior de kimun.legacy; borrar el store viejo; docs/archive y runs/ (historicos, no se tocan).

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree /home/jp/proyectos/kimun-kernel, rama feat/kernel-modulos, rebasada sobre main una vez integrada la tarea anterior. Se mueve con git mv para conservar la historia, en este orden: kernel, lib, legacy, ops, face; despues check_rings; despues anclas y docs. MAPA (copia de docs/v2/drafts/diseno-kernel-en-modulos.md §3; los nombres son sin el prefijo kimun.). kernel.base = kernel.err, kernel.envelope, kernel.canon, kernel.ref. kernel.ports = kernel.ports (pasa a kernel.ports.core) y host.{hash, lazy, text, ulid, default, git, seen, author, treesitter, datalevin}. kernel.graph = kernel.db, kernel.types. kernel.query = kernel.datalog, plugins.views, plugins.graph-db (pasa a kernel.query.graph), graph.model (kernel.query.model), graph.traversal (kernel.query.traversal). kernel.trees = surface.markdown.{cst, cst-ast, ast, profile, inline, render}, engine.ast-compact, surface.clojure-anchors. kernel.anchoring = surface.declared-anchors, surface.markdown.anchors. kernel.projection = kernel.merge, plugins.write-seen (pasa a kernel.projection.write). kernel.support = plugins.support. lib.declare = surface.{declare, reading, generate, propositions, include}, plugins.authoring. lib.session = engine.session, kernel.repl. lib.models = surface.models.* menos store, mas surface.parse-contract. lib.links = surface.links.*. lib.analysis = graph.{analysis, query, io}. lib.notation = plugins.notation, plugins.spec-export, surface.spec-read. lib.typing = plugins.typing. legacy = kernel.{store, revision, mmap, route, route-tree, plan, node, edge, tree, anchor}, host.{fs-store, store-cache}, surface.{store-io, docs, fields, sections, semantic, diagnostics, changes, heartbeat, signals}, surface.models.store, surface.markdown.plan, surface.index.*, graph.{edges, store, export}. ops = plugins.sexpr-sdk (ops.sdk), plugins.core-plugins (ops.plugins). face = cli.* (face.cli.*), surface.mcp (face.mcp), surface.http.* (face.http.*), surface.errors (face.errors), surface.code-mode (face.code-mode). Cada hoja conserva su nombre, salvo los renombres marcados entre parentesis. REGLAS que escribe check_rings (bb lint ejecuta scripts/check_rings.clj, ver bb.edn). Todo modulo del kernel puede requerir kernel.base. Ademas: ports no requiere otro modulo del kernel; graph requiere ports; query requiere graph; trees requiere graph y ports; anchoring requiere trees, graph y ports; projection requiere trees, graph, anchoring y ports; support requiere graph, query y anchoring. Ningun modulo del kernel requiere lib, legacy, ops ni face. La regla de def global mutable vale para todo el kernel menos ports. lib requiere kernel y lib. legacy requiere kernel, lib y legacy. ops requiere todo menos face. face requiere todo. Las librerias externas (clojure., babashka., sci., cheshire., clj-yaml., org.httpkit.) se permiten donde hoy se permiten en el ring de origen de cada namespace. DEUDA: un mapa (def pending-crossings) namespace -> conjunto de requires que hoy violan una regla, con el mismo contrato que el pending-graph-crossings actual: un cruce fuera del mapa falla, y una entrada que ya no hace falta tambien falla, asi que el mapa solo puede achicarse. DECISIONES: (a) Si un archivo no aparece en el mapa, el ejecutor lo ubica por sus requires y lo dice en el REPORT. (b) Si al mover aparece un cruce que las reglas prohiben, va a pending-crossings (la regla no se tuerce) y el REPORT lo lista. (c) Las anclas de kimun/*.clj se comprueban con bin/kimun declare anchors: el movimiento no deja ninguna rota. (d) En docs/v2/principios.md se reemplaza la frase 'Los anillos de kimun todavia no son esos modulos...' de la decision 'El kernel en modulos' por una que diga que el kernel ya esta repartido en esos modulos (sin Accion), que check_rings los hace cumplir y que el store viejo vive en kimun.legacy en cuarentena. (e) Comandos: bb y bin/kimun corren como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb ...; las e2e van sin flock. (f) La evidencia y REPORT.md van en runs/subagents/2026-11-30-task-namespaces-por-modulo-y-regla-en-check-rings/.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check limpio
- bin/kimun declare anchors sin anclas rotas nuevas
- cd prototypes/kimun-web && python3 -m pytest bridge/tests (todos pasan)
- cd prototypes/kimun-web && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

No queda ningun namespace kimun.host., kimun.engine., kimun.surface., kimun.plugins., kimun.cli. ni kimun.graph. en src/ ni en test/. bb lint aplica las REGLAS del implementation_path. La suite y los invariantes estan verdes. declare anchors no muestra anclas rotas nuevas. La evidencia esta en runs/subagents/2026-11-30-task-namespaces-por-modulo-y-regla-en-check-rings/.

FILE:instruccion
Cold-bundle de la tarea task-namespaces-por-modulo-y-regla-en-check-rings: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check limpio
- bin/kimun declare anchors sin anclas rotas nuevas
- cd prototypes/kimun-web && python3 -m pytest bridge/tests (todos pasan)
- cd prototypes/kimun-web && npx vitest run && npm run build && npx playwright test (todos pasan)

