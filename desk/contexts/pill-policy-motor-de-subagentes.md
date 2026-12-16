---
sldb:
  by: agent
  at: '2026-12-16T16:50:14Z'
  authority: generated
  via: save_document_payload
# pill-xxx
id: pill-policy-motor-de-subagentes
status: active
summary: Los subagentes, ejecutores y revisores corren solo con opencode y DeepSeek
  flash gratis; ni pi ni muse, porque cobran. Claude solo si la tarea pide un modelo
  de nivel Sonnet u Opus.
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

Orden del dueño vía el coordinador (2026-12-16): pi --provider deepseek usa la API directa y se cobra (además quedó sin saldo), y muse genera cobro; opencode trae DeepSeek flash gratis.

## When

_Describe when an agent should apply this pill._

Siempre que se despache un subagente, un ejecutor o un revisor (deskops review preflight, bundle o doc).

## Where

_Name the files, surfaces, or scope this pill applies to._

Despacho de workers por herdr, deskops review, scripts/opencode_review.sh y desk/runtimes/.

## How

_Describe the correct way to apply this guidance._

Usar opencode run --pure -m opencode/deepseek-v4.1-flash-free, sin MCP salvo serena. Revisiones del desk: deskops review <kind> <task> --engine runtime-opencode-deepseek-flash. Solo si la tarea de verdad requiere un modelo de nivel Sonnet u Opus, usar Claude y decir por qué.

## How Not

_Describe the shortcut or failure mode to avoid._

No lanzar subagentes con pi (ni --provider deepseek ni --provider meta). No usar muse. No usar los perfiles runtime-pi-deepseek-flash ni runtime-muse (archivados). No cargar MCPs salvo serena.
