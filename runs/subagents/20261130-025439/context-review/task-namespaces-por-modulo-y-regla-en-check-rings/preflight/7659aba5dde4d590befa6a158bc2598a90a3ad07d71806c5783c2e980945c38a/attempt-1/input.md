FILE:desk/tasks/task-namespaces-por-modulo-y-regla-en-check-rings.md
---
sldb:
  by: agent
  at: '2026-11-30T02:39:35Z'
  authority: generated
  via: create_document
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

En el mismo worktree y rama que la tarea anterior, ya integrada. Mover con git mv para conservar historia. Orden: kernel, lib, legacy, ops, face; despues check_rings; despues anclas y docs. DECISIONES: (a) donde §3 dice "graph.model y graph.traversal -> query", quedan como kimun.kernel.query.model y kimun.kernel.query.traversal; graph.analysis, graph.query y graph.io van a kimun.lib.analysis.{analysis, query, io}. (b) Los nombres de hoja se conservan salvo colision o los que §3 renombra (ports.core, query.graph, ops.sdk, ops.plugins). (c) Si un archivo no aparece en la tabla de §3, el ejecutor lo ubica por sus requires y lo dice en el REPORT. (d) Si al mover aparece un cruce que §3 prohibe y la tarea anterior no corto, se escribe en un mapa de deuda nombrado en check_rings (no se tuerce la regla) y el REPORT lo lista. (e) Las anclas de kimun/*.clj se comprueban con bin/kimun declare anchors: ninguna queda rota por el movimiento.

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

No queda ningun namespace kimun.host., kimun.engine., kimun.surface., kimun.plugins., kimun.cli. ni kimun.graph. en src/ ni test/; bb lint aplica las reglas de §3; la suite y los invariantes estan verdes; declare anchors no muestra anclas rotas nuevas; evidencia en runs/subagents/2026-11-29-task-namespaces-por-modulo-y-regla-en-check-rings/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-namespaces-por-modulo-y-regla-en-check-rings: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

