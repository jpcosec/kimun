---
sldb:
  by: agent
  at: '2026-12-24T15:15:58Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige-bundle-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: bundle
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
run_dir: runs/subagents/review-task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige/context-review/task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige/bundle/5d9b6be733d2f3fe1158561042f0ac01c4e5c50dd4ffe139017bbb10c48f5247/attempt-1
input_sha256: 5d9b6be733d2f3fe1158561042f0ac01c4e5c50dd4ffe139017bbb10c48f5247
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 9d091a345c0ac08918eaff1a42ae630c66b05f0702d6bcd23a8850808a04fc43
output_sha256: 821b2fc6e5d2dbd7eb3f78faf8630ab2f6e325261684eb25a0d5e45920007fe4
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
created_at: '2026-12-24T15:14:55+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-24T15:15:44+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Bundle review of task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige

## Summary

_Summarize what was reviewed and the evidence this receipt records._

bundle review of task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: http ofrece todos los grupos, igual que cli y mcp: su ruta POST /api/eval evalúa cualquier función del SDK, así que no se puede achicar sin quitar funciones. El contexto es el mapa que hoy recibe make-sdk-fns (:root :session-box :allow-writes? :reload-fn :contributors :cache-opts :external-roots). Un nombre repetido es una excepción con el estilo de kimun.base.interface.err. La línea base del catálogo se saca de main antes del cambio, con (sdk-catalog), y queda como archivo de resources del test. Más arriba: el que ya depende del otro. Dominio: todo menos base, host y envelope. La cuenta de bricks por project va en el mensaje del commit.; disposed_by deskops
