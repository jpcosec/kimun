---
sldb:
  by: agent
  at: '2026-11-28T03:03:27Z'
  authority: generated
  via: create_document
# review-<task>-<kind>-<n>
id: review-task-web-vista-de-grafo-por-foco-evidence-commit-2
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: evidence
# kind evidence only: tests | commit | atom | materialization | document | external
fact: commit
# kind evidence only: what the producer verified, one item per line
value: b32893a03c2905bd273c4d6060ffa7dd2829b343
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-web-vista-de-grafo-por-foco@sha256:824ba20a8e18981abe57a0c8bfcd83ee7837f649c798ca31065337f8eca8cf0e
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: deskops-closeout
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: ''
input_sha256: 9cbce9a73be98ad217a33c9a743772cb2186c0349aff9f9db0f14e0588511526
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: ''
output_sha256: ''
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'verified: commit b32893a03c2905bd273c4d6060ffa7dd2829b343'
# ISO 8601 timestamp
created_at: '2026-11-28T03:03:26.568062+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-28T03:03:26.568062+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Closeout evidence commit of task-web-vista-de-grafo-por-foco

## Summary

_Summarize what was reviewed and the evidence this receipt records._

closeout verify checked commit: b32893a03c2905bd273c4d6060ffa7dd2829b343

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: verified: commit b32893a03c2905bd273c4d6060ffa7dd2829b343
