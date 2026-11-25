FILE:desk/tasks/task-previsualizar-recetas-de-kimun.md
---
sldb:
  by: agent
  at: '2026-11-25T05:37:52Z'
  authority: generated
  via: save_document_payload
id: task-previsualizar-recetas-de-kimun
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- src/kimun/surface/generate.cljc
- src/kimun/cli/commands/declare.cljc
- src/kimun/surface/mcp.cljc
- test/kimun/surface/generate_test.cljc
- test/kimun/cli/generate_test.cljc
- test/kimun/cli/mcp_test.cljc
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-generate-leftovers-http-over-propositions-and-orphan-files.md
---

# Previsualizar recetas de Kimun

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Previsualizar recetas de Kimun

## Scope

_State what is in scope and what is out of scope._

Agregar previsualizacion pura y sin escritura en disco de recetas (generated path recipe): (1) funcion pura kimun.surface.generate/preview reutilizando generate/run y permitiendo filtrar opcionalmente un subconjunto de rutas declaradas (error tipado :declare/unknown-generated si se pide una ruta no declarada), (2) subcomando CLI `kimun declare preview [PATH...]` en kimun.cli.commands.declare que valida destinos con check-target! y devuelve {:root :files [{:path :text :bytes :declared-at}] :summary {:files :bytes}} sin tocar el disco, y (3) herramienta MCP de solo lectura `kimun_declare_preview` (:read-only true, propiedad opcional paths) en kimun.surface.mcp.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. En src/kimun/surface/generate.cljc agregar `preview` puro (con docstring para bb lint) que filtre/ordene recetas pedidas y delegue en `run`. 2. En src/kimun/cli/commands/declare.cljc agregar `preview-of` y registrarlo como `"preview"` en `commands` (actualizando el texto de ayuda en main.cljc si corresponde). 3. En src/kimun/surface/mcp.cljc registrar `kimun_declare_preview` (:read-only true). 4. Escribir tests unitarios y de integracion CLI/MCP en test/kimun/surface/generate_test.cljc, test/kimun/cli/generate_test.cljc y test/kimun/cli/mcp_test.cljc verificando igualdad exacta de bytes contra `declare generate`, filtro por PATH, error en ruta desconocida/prohibida y arbol git intacto.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb lint
- Tanda dirigida (generate_test, cli/generate_test, cli/mcp_test + 20 namespaces) y bb test completo con tree-sitter pod: available y :fail 0 :error 0
- bb oracle y bin/kimun include check limpios; evidencia en runs/subagents/YYYY-MM-DD-previsualizar-recetas/REPORT.md

## Done When

_Name the observable condition that makes the task complete._

declare preview y kimun_declare_preview devuelven exactamente los mismos bytes que declare generate sin escribir ni crear archivos, con tests unitarios y CLI/MCP en verde y evidencia en runs/subagents/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-previsualizar-recetas-de-kimun: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

