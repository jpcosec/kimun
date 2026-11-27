---
sldb:
  by: agent
  at: '2026-11-27T05:45:14Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli.md
- desk/tasks/task-implementar-kernel-como-bd-tipada-y-repl-de-s-expressions.md
- desk/tasks/task-tipado-universal-y-compactacion-de-ast-con-auto-indexacion.md
- desk/tasks/task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd.md
- desk/tasks/task-verificar-y-blindar-compilable-autonomo-con-babashka.md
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

- Definir anillos estrictos y eliminar dependencias hacia CLI [draft] - Mover constructores de envelope al anillo 0 y errores/store-io al anillo 3, inyectar el runner por contexto en http y mcp, y endurecer check_rings.clj contra importaciones hacia afuera o requiring-resolve entre anillos.
- Implementar kernel como BD tipada y REPL de S-expressions [draft] - Agregar kimun.kernel.{types,db,repl} puros en anillo 0, kimun.engine.session en anillo 2 para sesion REPL viva con sci, y extender kimun.surface.declare para exportar def/defn compartibles y formas def-type, type-of, def-plugin y def-command.
- Tipado universal y compactacion de AST con auto-indexacion [draft] - Extender frontmatter en cst.cljc, soportar anclas Clojure :def/:ns/:docstring/:ns-docstring + code-outline y lectura :code en reading.cljc, implementar engine.ast_compact y plugins.typing, y agregar kimun/architecture.clj.
- CLI declarativo por plugins REPL y superficies sobre BD [draft] - Crear plugins.{graph_db,core_plugins}, cli.repl y cablear main.cljc para evaluar S-expressions (eval, '(...)', repl), listar/cargar plugins gobernados desde kimun/plugins/*.clj, inspeccionar/compactar tipos (types list|check|compact), consultar graph cycles/path sobre proposiciones, detectar huerfanos en declare generate --check y exponer DB/plugins en MCP y HTTP.
- Verificar y blindar compilable autonomo con Babashka [draft] - Verificar y blindar bb jar y bb release --local-bb con pruebas de integracion sobre REPL en S-expressions, plugins gobernados del proyecto, tipado y pod de Tree-sitter en ambiente aislado.
