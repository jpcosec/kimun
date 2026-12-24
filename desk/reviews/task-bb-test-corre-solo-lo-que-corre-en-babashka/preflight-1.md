---
sldb:
  by: agent
  at: '2026-12-24T22:17:27Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-bb-test-corre-solo-lo-que-corre-en-babashka-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:st/<Model>/<id> or empty for reviews of plan nodes
subject: doc:st/TaskCodeDoc/task-bb-test-corre-solo-lo-que-corre-en-babashka@sha256:6b89fef8ebb705de5455a7c99848d1f5eda175c4a7b9b5b50584676e959f1e78
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-claude-haiku-reviewer
actor: deskops
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/review-task-bb-test-corre-solo-lo-que-corre-en-babashka/context-review/task-bb-test-corre-solo-lo-que-corre-en-babashka/preflight/95fcaa0df964b11966cf75a941a96bc20766481463a921d8353b21e8447b3354/attempt-1
input_sha256: 95fcaa0df964b11966cf75a941a96bc20766481463a921d8353b21e8447b3354
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 6b89fef8ebb705de5455a7c99848d1f5eda175c4a7b9b5b50584676e959f1e78
output_sha256: a6d2d0f04578396705eaebdd69bea9f79f8bddf6e754b92043ba3013c38608c2
# pending | accepted | rejected | incomplete
verdict: accepted
reason: '1 y 5) quedan en bb test los tests de los bricks de projects/cli y los de
  projects/kimun/test que lanzan un script de bb como proceso (lint, arch, versions,
  release); la regla de no cargar otros componentes vale para el proceso de bb test,
  no para los que lanza. 2) un paso sobra si ningún test ni script del job lo usa;
  se comprueba en el CI. 3) ON=bb corre exactamente lo mismo que bb test. 4) línea
  base: 1.092 tests en la JVM sobre 764ef5f1, contados por la línea TOTAL.'
# ISO 8601 timestamp
created_at: '2026-12-24T22:16:17+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-24T22:17:18+00:00'
disposed_by: deskops
# e.g. system:deskops
tags: []
---

# Preflight review of task-bb-test-corre-solo-lo-que-corre-en-babashka

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review of task-bb-test-corre-solo-lo-que-corre-en-babashka

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: 1 y 5) quedan en bb test los tests de los bricks de projects/cli y los de projects/kimun/test que lanzan un script de bb como proceso (lint, arch, versions, release); la regla de no cargar otros componentes vale para el proceso de bb test, no para los que lanza. 2) un paso sobra si ningún test ni script del job lo usa; se comprueba en el CI. 3) ON=bb corre exactamente lo mismo que bb test. 4) línea base: 1.092 tests en la JVM sobre 764ef5f1, contados por la línea TOTAL.; disposed_by deskops
