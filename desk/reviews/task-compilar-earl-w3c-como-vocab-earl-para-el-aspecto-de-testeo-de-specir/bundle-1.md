---
sldb:
  by: agent
  at: '2026-12-22T22:36:39Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir-bundle-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: bundle
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:st/<Model>/<id> or empty for reviews of plan nodes
subject: doc:st/TaskCodeDoc/task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir@sha256:7ff58226b929dd64614f0836ce0894599c7df0898972fe52117122d4b8a5f882
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-claude-haiku-reviewer
actor: deskops
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/review-task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir/context-review/task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir/bundle/b1959d95001c27937c51dd7b3a65f8e024aa822b8576ea51391efd1579571db1/attempt-1
input_sha256: b1959d95001c27937c51dd7b3a65f8e024aa822b8576ea51391efd1579571db1
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 7ff58226b929dd64614f0836ce0894599c7df0898972fe52117122d4b8a5f882
output_sha256: 8ae2f2b0041ba2835bff87519aa9945b8570dbc9dddbaa41553f1c086985ce34
# pending | accepted | rejected | incomplete
verdict: accepted
reason: La fuente es sources/earl.ttl, sin red; los conteos suben en uno sobre los
  de Hydra; :lost lo informa vocab compile y vocab check, no sources.edn; la columna
  de reemplazo va con guion.
# ISO 8601 timestamp
created_at: '2026-12-22T22:28:26+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-22T22:36:30+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Bundle review of task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir

## Summary

_Summarize what was reviewed and the evidence this receipt records._

bundle review of task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: La fuente es sources/earl.ttl, sin red; los conteos suben en uno sobre los de Hydra; :lost lo informa vocab compile y vocab check, no sources.edn; la columna de reemplazo va con guion.; disposed_by deskops
