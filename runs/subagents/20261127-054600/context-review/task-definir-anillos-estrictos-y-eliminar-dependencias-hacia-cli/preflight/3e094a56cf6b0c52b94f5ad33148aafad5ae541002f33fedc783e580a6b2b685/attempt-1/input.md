FILE:desk/tasks/task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli.md
---
sldb:
  by: agent
  at: '2026-11-27T05:44:23Z'
  authority: generated
  via: save_document_payload
id: task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/arquitectura-anillos-plugins.md
depends_on: []
pills: []
files:
- src/kimun/kernel/envelope.cljc
- src/kimun/surface/errors.cljc
- src/kimun/surface/store_io.cljc
- src/kimun/surface/http.cljc
- src/kimun/surface/http/guard.cljc
- src/kimun/surface/http/routes.cljc
- src/kimun/surface/http/views.cljc
- src/kimun/surface/mcp.cljc
- src/kimun/surface/index/cache.cljc
- src/kimun/cli/out.cljc
- src/kimun/cli/errors.cljc
- src/kimun/cli/store.cljc
- src/kimun/cli/commands/serve.cljc
- scripts/check_rings.clj
- docs/v2/03-estandares-de-codigo.md
- test/kimun/kernel/envelope_test.cljc
- test/kimun/lint_test.cljc
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-declared-debt-of-the-new-path.md
---

# Definir anillos estrictos y eliminar dependencias hacia CLI

## Rationale

_Explain why this task exists or the business driver behind it._

Imponer anillos concentricos estrictos de adentro hacia afuera (docs/v2/drafts/arquitectura-anillos-plugins.md) y cortar toda dependencia de surface.* y graph.* hacia cli.*.

## Goal

_Describe the concrete result this task must produce._

Mover constructores de envelope al anillo 0 y errores/store-io al anillo 3, inyectar el runner por contexto en http y mcp, y endurecer check_rings.clj contra importaciones hacia afuera o requiring-resolve entre anillos.

## Scope

_State what is in scope and what is out of scope._

src/kimun/kernel/envelope.cljc, src/kimun/surface/errors.cljc, src/kimun/surface/store_io.cljc, src/kimun/surface/http*, src/kimun/surface/mcp.cljc, src/kimun/surface/index/cache.cljc, src/kimun/cli/{out,errors,store,commands/serve}.cljc, scripts/check_rings.clj, docs/v2/03-estandares-de-codigo.md y pruebas.

## Implementation Path

_Outline the expected implementation route or affected surface._

Crear kimun.kernel.envelope (ok, failure, exit-code), kimun.surface.errors (wrap) y kimun.surface.store_io (*wait*, open!, resolve-store). Hacer que cli.out, cli.errors y cli.store deleguen a esos namespaces. Quitar todo require/requiring-resolve hacia kimun.cli.* en surface.* e inyectar :run en http y mcp. Actualizar rings y check-file en scripts/check_rings.clj para anillos 0..4 (kernel < host < surface.markdown/engine < surface/graph/plugins < cli). Agregar pruebas en envelope_test.cljc y lint_test.cljc.

## Validation

_List the checks required before this task can close._

- bb lint con rings and docstrings ok y 0 dependencias hacia kimun.cli fuera de cli/
- Tests dirigidos de envelope, lint, mcp, http y cache verdes con KIMUN_POD

## Done When

_Name the observable condition that makes the task complete._

Ningun archivo bajo src/kimun/ fuera de cli/ requiere o resuelve kimun.cli.*, bb lint falla ante cruces hacia afuera y las pruebas pasan.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

