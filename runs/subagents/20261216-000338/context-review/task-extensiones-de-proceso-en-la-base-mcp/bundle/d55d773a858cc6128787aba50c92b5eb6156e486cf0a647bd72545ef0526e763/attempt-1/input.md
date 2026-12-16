FILE:desk/tasks/task-extensiones-de-proceso-en-la-base-mcp.md
---
sldb:
  by: agent
  at: '2026-12-16T00:00:42Z'
  authority: generated
  via: create_document
id: task-extensiones-de-proceso-en-la-base-mcp
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Extensiones de proceso en la base mcp

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-15: extensiones de proceso en MCP aceptadas (equivalente de python -m sldb mcp --extension), como mecanismo de la base mcp de Polylith (bases/mcp), aparte de los paquetes de Anillo 4. Hoy docs/v2/18 lo lista como gap aceptado.

## Goal

_Describe the concrete result this task must produce._

kimun mcp --extension CMD arranca un proceso externo que anuncia herramientas por un protocolo de registro (JSON por stdio); tools/list las incluye y tools/call las enruta al proceso, con :read-only declarado por la extensión.

## Scope

_State what is in scope and what is out of scope._

bases/mcp/src/kimun/mcp/{command,mcp}.cljc, opción en bases/cli specs, tests en bases/mcp/test con una extensión fixture, docs/v2/06 §mcp y docs/v2/18 (quitar el gap).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.mcp

## Done When

_Name the observable condition that makes the task complete._

Con una extensión fixture (script) que registra una herramienta, tools/list la anuncia, tools/call devuelve su respuesta, una extensión que muere da error MCP tipado sin tumbar el servidor; bb lint y tests de bases/mcp verdes; docs 06 y 18 actualizados.

FILE:instruccion
Cold-bundle de la tarea task-extensiones-de-proceso-en-la-base-mcp: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.mcp

