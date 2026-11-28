---
sldb:
  by: agent
  at: '2026-11-28T01:40:24Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-referencias-comunes-entre-vistas-evidence-tests-2
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: tests
# kind evidence only: what the producer verified, one item per line
value: prototypes/kimun-web/bridge/tests/test_bridge.py
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-referencias-comunes-entre-vistas@sha256:090d150ce15a8be9de92dab1d666630bd3a80401974ceff815e14d16951d976f
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: b423279f1d78f59caa285361914a3748c0aa34fba96b06a7c9850b25424e20e2
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: tests prototypes/kimun-web/bridge/tests/test_bridge.py'
# ISO 8601 timestamp
created_at: '2026-11-28T01:40:24.047467+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-28T01:40:24.047467+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence tests of task-referencias-comunes-entre-vistas

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked tests: prototypes/kimun-web/bridge/tests/test_bridge.py

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: tests prototypes/kimun-web/bridge/tests/test_bridge.py
