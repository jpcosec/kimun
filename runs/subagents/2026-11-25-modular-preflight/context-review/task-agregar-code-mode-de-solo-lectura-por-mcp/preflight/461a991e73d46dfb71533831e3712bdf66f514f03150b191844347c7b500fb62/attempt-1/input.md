FILE:desk/tasks/task-agregar-code-mode-de-solo-lectura-por-mcp.md
---
sldb:
  by: agent
  at: '2026-11-25T05:38:25Z'
  authority: generated
  via: save_document_payload
id: task-agregar-code-mode-de-solo-lectura-por-mcp
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- src/kimun/surface/code_mode.cljc
- src/kimun/cli/code_mode_worker.cljc
- src/kimun/cli/commands/code.cljc
- src/kimun/cli/main.cljc
- src/kimun/surface/mcp.cljc
- test/kimun/surface/code_mode_test.cljc
- test/kimun/cli/code_mode_mcp_test.cljc
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Agregar Code Mode de solo lectura por MCP

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Agregar Code Mode de solo lectura por MCP

## Scope

_State what is in scope and what is out of scope._

Agregar Code Mode de solo lectura sobre Clojure SCI aislado y proceso hijo terminable: (1) modulo puro `src/kimun/surface/code_mode.cljc` con `catalog` y evaluador SCI fijado al namespace `kimun.code` (`:classes {:allow []}` sin interop Java, denegando eval/load-string/slurp/spit/alter-var-root, exponiendo como `sdk/*` unicamente funciones de solo lectura: `sdk/catalog`, `sdk/read`, `sdk/anchors`, `sdk/terms`, `sdk/about`, `sdk/about-path`, `sdk/members`, `sdk/changed`, `sdk/seen`, `sdk/health`; nunca `add` ni `generate`) y tope de salida serializada de 65536 bytes UTF-8 (`:code-mode/output-too-large`); (2) worker `src/kimun/cli/code_mode_worker.cljc` y comando `kimun code catalog|eval` en `src/kimun/cli/commands/code.cljc` que ejecuta la evaluacion en un subproceso `bb` hijo con timeout duro de 5000 ms (`$KIMUN_CODE_MODE_TIMEOUT_MS` opcional para tests) y `destroyForcibly` al expirar (`:code-mode/timeout`, sin dejar hilos huerfanos ni adquirir flock recursivo); (3) herramientas MCP `kimun_code_catalog` y `kimun_code_eval` (`:read-only true`) en `src/kimun/surface/mcp.cljc` (permitiendo expresiones que empiecen con `-` sin bloqueo de `option-like`).

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Implementar `kimun.surface.code-mode` (con docstrings en ns y vars publicas para `bb lint`). 2. Implementar `kimun.cli.code-mode-worker` (lee EDN de stdin `{:code :cwd :env}`, escribe envelope en EDN/JSON) y `kimun.cli.commands.code` con `ProcessBuilder` + `.waitFor` 5000 ms + `.destroyForcibly` al vencer; registrar grupo `"code"` en `kimun.cli.main`. 3. Registrar `kimun_code_catalog` y `kimun_code_eval` en `kimun.surface.mcp` (ajustando `option-like` o `:handler` para que `code` pueda ser cualquier expresion Clojure). 4. Escribir `test/kimun/surface/code_mode_test.cljc` y `test/kimun/cli/code_mode_mcp_test.cljc` (corridos junto a >=20 namespaces por regla SCI de AGENTS.md).

## Validation

_List the checks required before this task can close._

- bb lint (0 violaciones de anillos y docstrings)
- Tests automatizados en code_mode_test y code_mode_mcp_test (+ >=20 namespaces y bb test completo con pod): (a) expresion Clojure que consulta sdk/anchors y agrupa anclajes :mutated por :path, (b) bucle infinito `(while true)` cortado con destroyForcibly sin proceso vivo residual y `kimun mcp` respondiendo `ping` y otra llamada enseguida, (c) tope de 64 KiB (:code-mode/output-too-large), (d) rechazo de spit/slurp/File./System/sh/add/generate
- bb oracle y bin/kimun include check limpios; evidencia en runs/subagents/YYYY-MM-DD-code-mode-mcp/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

kimun_code_catalog y kimun_code_eval funcionan en subproceso terminable sin fugas de CPU tras timeout, sin acceso a escritura/interop/red, con bb lint y bb test en verde.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-agregar-code-mode-de-solo-lectura-por-mcp: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

