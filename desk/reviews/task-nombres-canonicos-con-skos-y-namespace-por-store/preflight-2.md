---
sldb:
  by: agent
  at: '2026-11-30T15:16:34Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-nombres-canonicos-con-skos-y-namespace-por-store-preflight-2
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-nombres-canonicos-con-skos-y-namespace-por-store@sha256:1266fa4867db8d5dd60488d9a3666bccd2745e227801ba273c5101d358a31c19
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261130-151406/context-review/task-nombres-canonicos-con-skos-y-namespace-por-store/preflight/c7cb42a1e164310d5a82863927dd42f7fb3ce2e80c4769660be20fc021aacdb1/attempt-1
input_sha256: c7cb42a1e164310d5a82863927dd42f7fb3ce2e80c4769660be20fc021aacdb1
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 735a5e68304c4fe85c5e46b254d6e168250e8befb59801de893f6dacd446122b
output_sha256: e7b3edf5773ad070ead2ff9465a855c36ba28d42bb2f3f24b6e91e32d99cdee3
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Aclaraciones vinculantes: (1) :key es el valor ya normalizado (NFKD, sin
  diacríticos, minúsculas, [a-z0-9]) y un grupo corresponde al canónico cuya forma
  normalizada es igual a :key; (2) los prefijos de vocabulario son las claves de resources/kimun/vocab/sources.edn
  (tarea de vocabularios) y ns p resuelve al contexto vocab.p; (3) un término de store-link
  se devuelve como {:ref "<ns>:<nombre>" :kind :term :ns :name :iri "<IRI del link><nombre>"
  :exists bool :matches [...]}; (4) el orden es por archivo: dentro de canon.clj,
  relation por nombre y luego proposiciones por la forma impresa de [A R B]; (5) web:
  solo se toca prototypes/kimun-web si su suite falla por este cambio, y lo mínimo
  para que vuelva a pasar.'
# ISO 8601 timestamp
created_at: '2026-11-30T15:14:19.148488+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-30T15:16:33.775464+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-nombres-canonicos-con-skos-y-namespace-por-store

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261130-151406/context-review/task-nombres-canonicos-con-skos-y-namespace-por-store/preflight/c7cb42a1e164310d5a82863927dd42f7fb3ce2e80c4769660be20fc021aacdb1/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Aclaraciones vinculantes: (1) :key es el valor ya normalizado (NFKD, sin diacríticos, minúsculas, [a-z0-9]) y un grupo corresponde al canónico cuya forma normalizada es igual a :key; (2) los prefijos de vocabulario son las claves de resources/kimun/vocab/sources.edn (tarea de vocabularios) y ns p resuelve al contexto vocab.p; (3) un término de store-link se devuelve como {:ref "<ns>:<nombre>" :kind :term :ns :name :iri "<IRI del link><nombre>" :exists bool :matches [...]}; (4) el orden es por archivo: dentro de canon.clj, relation por nombre y luego proposiciones por la forma impresa de [A R B]; (5) web: solo se toca prototypes/kimun-web si su suite falla por este cambio, y lo mínimo para que vuelva a pasar.
