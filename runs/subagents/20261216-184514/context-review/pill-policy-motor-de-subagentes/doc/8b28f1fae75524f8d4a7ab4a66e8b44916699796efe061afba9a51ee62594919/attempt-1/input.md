FILE:desk/contexts/pill-policy-motor-de-subagentes.md
---
sldb:
  by: agent
  at: '2026-12-16T18:45:09Z'
  authority: generated
  via: save_document_payload
# pill-xxx
id: pill-policy-motor-de-subagentes
status: active
summary: 'Los subagentes, ejecutores y revisores corren con Claude: Haiku para lo
  simple, Sonnet para lo más complejo. Prohibidos muse, pi y opencode. Encargos acotados:
  solo la Validation de la tarea.'
# e.g., language:python, library:pydantic
tags: []
pointers: []
---

# Policy: motor de subagentes

## What

_Define the context or guardrail this pill carries._

Qué harness y modelo usa cualquier subagente, ejecutor o revisor de contexto frío que se despache desde este repo.

## Why

_Explain why this context matters for safe execution._

Orden del dueño vía el coordinador (2026-12-16, regla actualizada): se acabó opencode; muse y pi siguen prohibidos (cobran).

## When

_Describe when an agent should apply this pill._

Siempre que se despache un subagente, un ejecutor o un revisor (deskops review preflight, bundle o doc).

## Where

_Name the files, surfaces, or scope this pill applies to._

Despacho de workers por herdr, deskops review, scripts/opencode_review.sh y desk/runtimes/.

## How

_Describe the correct way to apply this guidance._

Haiku (claude --model haiku) para encargos simples y para las revisiones del desk: deskops review <kind> <task> --engine runtime-claude-haiku. Sonnet (claude --model sonnet) para lo más complejo. Cada encargo se limita a la Validation de la tarea; nada fuera de ella.

## How Not

_Describe the shortcut or failure mode to avoid._

No usar muse, pi ni opencode. No usar los perfiles runtime-pi-deepseek-flash, runtime-muse ni runtime-opencode-deepseek-flash (archivados). No usar Opus para subagentes salvo que se pida. No ampliar el encargo más allá de la Validation de la tarea.

FILE:desk/tasks/Board.md
---
sldb:
  by: agent
  at: '2026-12-16T16:50:29Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70.md
# List of pill-xxx paths
pills:
- desk/contexts/pill-policy-motor-de-subagentes.md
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

Revisado contra el código el 2026-12-04 (kimun `4573e61a`).

- External oracle for canonical-bytes [closed] - `scripts/canon_oracle.py`, `bb oracle` en CI (`e4358a19`).
- Rewrite the pre-v2 spec2viz specs [closed] - `target-*.yml` en `docs/archive/architecture/spec2viz/` (`8aabeda4`).
- Contention test for heads commit! [obsolete] - `kimun.kernel.heads` se borró en `32f99400`. La escritura concurrente hoy es `save-many!` con lock cooperativo (`47fa55b8`).
- Unreachable objects report and GC groundwork [obsolete] - el inventario se sacó en `e1fccc5b` y el object store se retiró en `bc64debd` (`docs/v2/12`, K5).
- ULID monotonicity and clock adapter [superseded → drawer] - El dueño definió que ULID monotónico no es el identificador necesario; decisión archivada en `desk/drawer/tasks/task-ulid-descartado-retirar-puerto.md`.
- Node host parity for the v2 kernel [deferred] - postergado por la decisión 14; `kimun.host.*` hoy es `kernel.ports.*` (`183fc7e9`). No hay runner cljs.
- Test coverage and lint tooling for Babashka [open] - `bb lint` (`scripts/check_rings.clj`), `bb coverage` (`scripts/check_coverage.clj`), `bb test [filtro...]` y `bb oracle` en `ci.yml`. Solo falta ejecutar `:test` en JVM (`deps.edn`; requiere Clojure CLI además de Java).

## Task Details

_Generated from the task references above._

FILE:instruccion
Revisión en frío del documento PillDoc:pill-policy-motor-de-subagentes: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. El input es solo el documento compuesto y sus vecinos a un salto. No ejecutes nada.

