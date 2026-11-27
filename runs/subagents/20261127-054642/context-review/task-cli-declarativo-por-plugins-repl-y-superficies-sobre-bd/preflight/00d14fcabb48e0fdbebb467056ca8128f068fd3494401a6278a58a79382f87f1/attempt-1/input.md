FILE:desk/tasks/task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd.md
---
sldb:
  by: agent
  at: '2026-11-27T05:45:11Z'
  authority: generated
  via: save_document_payload
id: task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/arquitectura-anillos-plugins.md
depends_on:
- task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli
- task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions
- task-tipado-universal-y-compactacion-de-ast-con-auto-indexacion
pills: []
files:
- src/kimun/plugins/graph_db.cljc
- src/kimun/plugins/core_plugins.cljc
- src/kimun/cli/repl.cljc
- src/kimun/cli/main.cljc
- src/kimun/cli/commands/declare.cljc
- src/kimun/cli/commands/graph.cljc
- src/kimun/surface/propositions.cljc
- src/kimun/surface/generate.cljc
- src/kimun/surface/mcp.cljc
- src/kimun/surface/http/routes.cljc
- test/kimun/plugins/graph_db_test.cljc
- test/kimun/plugins/generate_orphans_test.cljc
- test/kimun/cli/repl_plugins_test.cljc
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-fichas-and-graph-queries-over-propositions.md
---

# CLI declarativo por plugins REPL y superficies sobre BD

## Rationale

_Explain why this task exists or the business driver behind it._

Convertir el CLI en un despachador declarativo extensible por plugins sobre el REPL del nucleo, llevar graph/HTTP/MCP sobre las proposiciones de kernel.db y detectar archivos generados huerfanos.

## Goal

_Describe the concrete result this task must produce._

Crear plugins.{graph_db,core_plugins}, cli.repl y cablear main.cljc para evaluar S-expressions (eval, '(...)', repl), listar/cargar plugins gobernados desde kimun/plugins/*.clj, inspeccionar/compactar tipos (types list|check|compact), consultar graph cycles/path sobre proposiciones, detectar huerfanos en declare generate --check y exponer DB/plugins en MCP y HTTP.

## Scope

_State what is in scope and what is out of scope._

src/kimun/plugins/{graph_db,core_plugins}.cljc, src/kimun/cli/{repl,main}.cljc, src/kimun/cli/commands/{declare,graph}.cljc, src/kimun/surface/{propositions,generate,mcp,http/routes}.cljc y pruebas.

## Implementation Path

_Outline the expected implementation route or affected surface._

En plugins.graph_db implementar db->graph para graph.* sobre proposiciones y en propositions/commands.declare soportar --proposition ID en declare about. En surface.generate escribir .kimun/generated-manifest.edn y reportar huerfanos (:orphan, exit 3) en --check. En plugins.core_plugins definir descriptores declarativos de plugins base (eval, repl, plugins, types + grupos vigentes) combinados con plugins gobernados en kimun/plugins/*.clj via engine.session. Cablear cli.repl, main.cljc (S-expr directa '(...)'), mcp y http/routes (/db/*, /plugins).

## Validation

_List the checks required before this task can close._

- bb lint limpio sin cruces hacia afuera
- Tests dirigidos de graph_db_test, generate_orphans_test, repl_plugins_test (incluyendo 0 ciclos en kimun/architecture.clj y plugin gobernado dinamico) verdes con KIMUN_POD

## Done When

_Name the observable condition that makes the task complete._

kimun '(...)' y kimun repl corren S-expressions sobre la BD, un plugin gobernado registra un subcomando CLI y tool MCP nuevo, graph cycles responde sobre Kimun mismo y --check detecta generados huerfanos.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

