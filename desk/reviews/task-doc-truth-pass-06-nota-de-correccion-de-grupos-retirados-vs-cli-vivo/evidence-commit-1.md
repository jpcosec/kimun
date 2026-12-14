---
sldb:
  by: agent
  at: '2026-12-14T08:01:42Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo-evidence-commit-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: commit
# kind evidence only: what the producer verified, one item per line
value: f2ac7b5d68b1f5646ecf4b8103fe5c6cd1df820c
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskDocsDoc:task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo@sha256:a9a7abdd1e9bb7a1c11c4116a1f9364c02864d075af4873ce5ea19dbb9da3d8e
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: 7a61b363de7ae43d07cb28b1ab00669661795cb9e4374e75f8a8591b6f9f9fd2
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: commit f2ac7b5d68b1f5646ecf4b8103fe5c6cd1df820c'
# ISO 8601 timestamp
created_at: '2026-12-14T08:01:41.696954+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-14T08:01:41.696954+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence commit of task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked commit: f2ac7b5d68b1f5646ecf4b8103fe5c6cd1df820c

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: commit f2ac7b5d68b1f5646ecf4b8103fe5c6cd1df820c
