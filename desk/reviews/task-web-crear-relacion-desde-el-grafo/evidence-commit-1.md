---
sldb:
  by: agent
  at: '2026-11-28T04:08:40Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-web-crear-relacion-desde-el-grafo-evidence-commit-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: commit
# kind evidence only: what the producer verified, one item per line
value: 394c3a45841c1381db627320c67355b7883e7ad6
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-web-crear-relacion-desde-el-grafo@sha256:dafc8ff525a220a94d77084c55d55fac8dcd77d5f526fcf22222d8a8411aa28a
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: 38fc3d7748df22609400cfd8a759d7ea6c01cdb87610ab09884a22decdcda8bf
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: commit 394c3a45841c1381db627320c67355b7883e7ad6'
# ISO 8601 timestamp
created_at: '2026-11-28T04:08:40.090913+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-28T04:08:40.090913+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence commit of task-web-crear-relacion-desde-el-grafo

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked commit: 394c3a45841c1381db627320c67355b7883e7ad6

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: commit 394c3a45841c1381db627320c67355b7883e7ad6
