---
sldb:
  by: agent
  at: '2026-12-24T15:15:39Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:st/<Model>/<id> or empty for reviews of plan nodes
subject: doc:st/TaskCodeDoc/task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige@sha256:9d091a345c0ac08918eaff1a42ae630c66b05f0702d6bcd23a8850808a04fc43
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-claude-haiku-reviewer
actor: deskops
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/review-task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige/context-review/task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige/preflight/7b5215b8359d385bda6c05184326fb15903f56cb0406838f92ffc22060677669/attempt-1
input_sha256: 7b5215b8359d385bda6c05184326fb15903f56cb0406838f92ffc22060677669
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 9d091a345c0ac08918eaff1a42ae630c66b05f0702d6bcd23a8850808a04fc43
output_sha256: e1f68a3eb90bb0d6922fba700ed81043aa04da88e3c2d9ca2462b2e8e48bbee9
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'http ofrece todos los grupos, igual que cli y mcp: su ruta POST /api/eval
  evalúa cualquier función del SDK, así que no se puede achicar sin quitar funciones.
  El contexto es el mapa que hoy recibe make-sdk-fns (:root :session-box :allow-writes?
  :reload-fn :contributors :cache-opts :external-roots). Un nombre repetido es una
  excepción con el estilo de kimun.base.interface.err. La línea base del catálogo
  se saca de main antes del cambio, con (sdk-catalog), y queda como archivo de resources
  del test. Más arriba: el que ya depende del otro. Dominio: todo menos base, host
  y envelope. La cuenta de bricks por project va en el mensaje del commit.'
# ISO 8601 timestamp
created_at: '2026-12-24T15:14:56+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-24T15:15:29+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Preflight review of task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review of task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: http ofrece todos los grupos, igual que cli y mcp: su ruta POST /api/eval evalúa cualquier función del SDK, así que no se puede achicar sin quitar funciones. El contexto es el mapa que hoy recibe make-sdk-fns (:root :session-box :allow-writes? :reload-fn :contributors :cache-opts :external-roots). Un nombre repetido es una excepción con el estilo de kimun.base.interface.err. La línea base del catálogo se saca de main antes del cambio, con (sdk-catalog), y queda como archivo de resources del test. Más arriba: el que ya depende del otro. Dominio: todo menos base, host y envelope. La cuenta de bricks por project va en el mensaje del commit.; disposed_by deskops
