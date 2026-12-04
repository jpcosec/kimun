---
sldb:
  by: agent
  at: '2026-12-04T15:53:13Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-kimun-doctor-unificado-lint-links-y-anclas-span-evidence-commit-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: commit
# kind evidence only: what the producer verified, one item per line
value: f3c36c192825ff935feefcf3ebcc5d49bfd167b5
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-kimun-doctor-unificado-lint-links-y-anclas-span@sha256:4fbd2003ffc9a4dc490bfb9082b0f32fe15032fcc9c8066febfcbce8939b0daa
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: 96a8e43a7123c0dc40d3f1faa4e0f93ad1e015fe145ee20e1c4bc9031c265f5f
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: commit f3c36c192825ff935feefcf3ebcc5d49bfd167b5'
# ISO 8601 timestamp
created_at: '2026-12-04T15:53:12.024486+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-04T15:53:12.024486+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence commit of task-kimun-doctor-unificado-lint-links-y-anclas-span

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked commit: f3c36c192825ff935feefcf3ebcc5d49bfd167b5

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: commit f3c36c192825ff935feefcf3ebcc5d49bfd167b5
