---
sldb:
  by: agent
  at: '2026-12-24T15:49:16Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-los-comandos-salen-de-la-cli-a-un-componente-command-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:st/<Model>/<id> or empty for reviews of plan nodes
subject: doc:st/TaskCodeDoc/task-los-comandos-salen-de-la-cli-a-un-componente-command@sha256:b83be4e2f6e50276a6254bc0af9463dea537ba5ef56d47c1f9959b1683a8fdf8
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-claude-haiku-reviewer
actor: deskops
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/review-task-los-comandos-salen-de-la-cli-a-un-componente-command/context-review/task-los-comandos-salen-de-la-cli-a-un-componente-command/preflight/9aae6969a00397a8347b86d1fd348c752c367e34dfdb82525139a27d4e973530/attempt-1
input_sha256: 9aae6969a00397a8347b86d1fd348c752c367e34dfdb82525139a27d4e973530
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: b83be4e2f6e50276a6254bc0af9463dea537ba5ef56d47c1f9959b1683a8fdf8
output_sha256: 50318de9d408220a63ea9981ad1fa0a8d534a267bbfbc8620c9fb24faa5a7d17
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'La interface es kimun.command.interface/run: argv, env, cwd y opciones; devuelve
  lo mismo que hoy devuelve kimun.cli.main/run ({:envelope :fmt}). La opción :groups
  es un mapa nombre de grupo a su spec y función, con la forma que ya usa la tabla
  de main; command trae los suyos y la base suma serve, mcp y resident. La tabla se
  mueve, no se duplica. La lógica dentro de commands/* se muda tal cual; repartirla
  entre componentes dueños es otra tarea. Línea base: grupos, subcomandos y ayuda
  capturados antes del cambio en un archivo de resources del test. Los tests afectados
  son los que salen de git grep kimun.cli.main en components. No parte hasta que sdk
  esté en main.'
# ISO 8601 timestamp
created_at: '2026-12-24T15:48:07+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-24T15:48:55+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Preflight review of task-los-comandos-salen-de-la-cli-a-un-componente-command

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review of task-los-comandos-salen-de-la-cli-a-un-componente-command

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: La interface es kimun.command.interface/run: argv, env, cwd y opciones; devuelve lo mismo que hoy devuelve kimun.cli.main/run ({:envelope :fmt}). La opción :groups es un mapa nombre de grupo a su spec y función, con la forma que ya usa la tabla de main; command trae los suyos y la base suma serve, mcp y resident. La tabla se mueve, no se duplica. La lógica dentro de commands/* se muda tal cual; repartirla entre componentes dueños es otra tarea. Línea base: grupos, subcomandos y ayuda capturados antes del cambio en un archivo de resources del test. Los tests afectados son los que salen de git grep kimun.cli.main en components. No parte hasta que sdk esté en main.; disposed_by deskops
