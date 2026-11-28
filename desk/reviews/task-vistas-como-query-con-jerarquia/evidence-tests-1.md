---
sldb:
  by: agent
  at: '2026-11-28T01:56:13Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-vistas-como-query-con-jerarquia-evidence-tests-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: tests
# kind evidence only: what the producer verified, one item per line
value: prototypes/kimun-web/bridge/tests/test_bridge.py
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-vistas-como-query-con-jerarquia@sha256:ee654be570a70b10d15d55d83f88845ea524844df09bfc59e92262b22889d02c
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: 42e9cd1d15755924d542b39c9df349d05dcd66c088e28882e765383b256a852c
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: tests prototypes/kimun-web/bridge/tests/test_bridge.py'
# ISO 8601 timestamp
created_at: '2026-11-28T01:56:13.824018+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-28T01:56:13.824018+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence tests of task-vistas-como-query-con-jerarquia

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked tests: prototypes/kimun-web/bridge/tests/test_bridge.py

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: tests prototypes/kimun-web/bridge/tests/test_bridge.py
