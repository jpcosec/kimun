---
sldb:
  by: agent
  at: '2026-12-24T15:28:34Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:st/<Model>/<id> or empty for reviews of plan nodes
subject: doc:st/TaskCodeDoc/task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir@sha256:51b163a2e472e0690b7ecabf7fa14ca1876c6dac22554383a58d184d5960de06
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-claude-haiku-reviewer
actor: deskops
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/review-task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir/context-review/task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir/preflight/9747b625233485813189e6b510aec1ba1defa870c16ad04036e437fbe5ca7601/attempt-1
input_sha256: 9747b625233485813189e6b510aec1ba1defa870c16ad04036e437fbe5ca7601
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 51b163a2e472e0690b7ecabf7fa14ca1876c6dac22554383a58d184d5960de06
output_sha256: c3d222a11285090692e264aabea20c8e24a41ee80a027be576986995c6aeedc5
# pending | accepted | rejected | incomplete
verdict: accepted
reason: Falta el paquete si la carpeta no tiene kimun_semantic, y el intérprete si
  no existe el ejecutable; la variable manda sobre el checkout; se copian los .py
  de kimun_semantic, sin tests; CI es la variable CI, como en los otros tests; el
  paquete extraído corre desde un jar en un temporal, que no ve el checkout; vigente
  es el estado que declara cada doc.
# ISO 8601 timestamp
created_at: '2026-12-24T15:27:37+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-24T15:28:17+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Preflight review of task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review of task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Falta el paquete si la carpeta no tiene kimun_semantic, y el intérprete si no existe el ejecutable; la variable manda sobre el checkout; se copian los .py de kimun_semantic, sin tests; CI es la variable CI, como en los otros tests; el paquete extraído corre desde un jar en un temporal, que no ve el checkout; vigente es el estado que declara cada doc.; disposed_by deskops
