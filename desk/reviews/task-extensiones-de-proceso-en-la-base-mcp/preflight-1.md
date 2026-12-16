---
sldb:
  by: agent
  at: '2026-12-16T00:05:31Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-extensiones-de-proceso-en-la-base-mcp-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-extensiones-de-proceso-en-la-base-mcp@sha256:623f7f6ba7989e28b0414a23e4b1e677f66a827406ee6cfb56a61c7acc1d9697
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261216-000329/context-review/task-extensiones-de-proceso-en-la-base-mcp/preflight/bf08ab2ec96742583c16965291ae5402b5f606ee608cc87df06adb350ceb1fe4/attempt-1
input_sha256: bf08ab2ec96742583c16965291ae5402b5f606ee608cc87df06adb350ceb1fe4
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: e81090811083359d6f99d1212f798755433db42dffea29f9c9291c0cb576636c
output_sha256: adfca94554bfd976847a28bea2a58fb366a985c9c030395dd3230b756d43aa1f
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Contrato fijado (reusa el estándar, no inventa protocolo): (1) una extensión
  es un servidor MCP por stdio (JSON-RPC 2.0): kimun mcp le hace initialize + tools/list
  al arrancar y le reenvía tools/call; (2) :read-only = la anotación estándar readOnlyHint
  de cada tool de la extensión; (3) opción: kimun mcp --extension ''CMD ARGS'', repetible;
  (4) extensión que murió o no responde en 30 s → error JSON-RPC -32603 con data {type
  mcp/extension-failed, extension CMD}, el servidor sigue; colisión de nombre con
  una tool de kimun → la extensión no se monta y se avisa por stderr; (5) docs/v2/18:
  la fila del gap pasa a describir el mecanismo implementado.'
# ISO 8601 timestamp
created_at: '2026-12-16T00:03:36Z'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-16T00:05:30Z'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-extensiones-de-proceso-en-la-base-mcp

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261216-000329/context-review/task-extensiones-de-proceso-en-la-base-mcp/preflight/bf08ab2ec96742583c16965291ae5402b5f606ee608cc87df06adb350ceb1fe4/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Contrato fijado (reusa el estándar, no inventa protocolo): (1) una extensión es un servidor MCP por stdio (JSON-RPC 2.0): kimun mcp le hace initialize + tools/list al arrancar y le reenvía tools/call; (2) :read-only = la anotación estándar readOnlyHint de cada tool de la extensión; (3) opción: kimun mcp --extension 'CMD ARGS', repetible; (4) extensión que murió o no responde en 30 s → error JSON-RPC -32603 con data {type mcp/extension-failed, extension CMD}, el servidor sigue; colisión de nombre con una tool de kimun → la extensión no se monta y se avisa por stderr; (5) docs/v2/18: la fila del gap pasa a describir el mecanismo implementado.
