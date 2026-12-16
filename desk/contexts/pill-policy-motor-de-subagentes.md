---
sldb:
  by: agent
  at: '2026-12-16T18:45:52Z'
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

Siempre que se despache un subagente, un ejecutor o un revisor (deskops review preflight, bundle o doc). Simple (Haiku): correr la Validation de una tarea, revisiones de contexto frío, un cambio en un solo archivo o en documentación. Complejo (Sonnet): cambios de código en varios componentes o diseño.

## Where

_Name the files, surfaces, or scope this pill applies to._

Despacho de workers por herdr, deskops review, scripts/opencode_review.sh y desk/runtimes/.

## How

_Describe the correct way to apply this guidance._

Haiku (claude --model haiku) para encargos simples y para las revisiones del desk: deskops review <kind> <task> --engine runtime-claude-haiku. Sonnet (claude --model sonnet) para lo más complejo. Cada encargo se limita a la Validation de la tarea; nada fuera de ella.

## How Not

_Describe the shortcut or failure mode to avoid._

No usar muse, pi ni opencode. No usar los perfiles archivados runtime-pi-deepseek-flash, runtime-muse ni runtime-opencode-deepseek-flash. Opus solo si el dueño o el coordinador lo piden explícitamente, dejándolo dicho en el encargo. No ampliar el encargo más allá de la Validation de la tarea.
