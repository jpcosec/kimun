---
sldb:
  by: agent
  at: '2026-12-16T00:05:47Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-valor-operacional-de-g-como-sh-validationreport-por-contexto-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | doc | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-valor-operacional-de-g-como-sh-validationreport-por-contexto@sha256:070a62999987663b1844048521d5c007bbbc8b42d888c25f237d52cc0cf08437
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261216-000351/context-review/task-valor-operacional-de-g-como-sh-validationreport-por-contexto/preflight/d182f6219fb085e731fe840bd63f57871be8c87db77e02382f56d873a3efe408/attempt-1
input_sha256: d182f6219fb085e731fe840bd63f57871be8c87db77e02382f56d873a3efe408
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 4a631480662506ab8c91d0176e634e34703a4ee64b15ad643ed54117d7462d9a
output_sha256: 9ec258d23110b58998985288faf2482efffd7a06b2abf64d7bffaad7994d9f95
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Contrato fijado: (7) contexto = el :context kimun de la proposición (grafo
  nombrado urn:kimun:context:<ctx> del mapeo turtle), por defecto el de la propia
  proposición; (1) un shape cubre el hecho (R A B) si apunta a A (sh:targetNode A
  o sh:targetClass de un tipo de A, con subclases) y tiene un sh:property con sh:path
  R; (2) :false si hay al menos un resultado sh:Violation con focusNode A y resultPath
  R; Warning/Info no lo vuelven false y se devuelven en :results; varios → :false
  con todos; (3) solo lectura: el test compara el conteo de proposiciones antes/después;
  (4) op SDK (operational-value prop-id) y (operational-value prop-id {:context c})
  → {:value :true|:false|:unknown :results [...] :shapes [...]}, entrada de catálogo
  categoría query; (5) fixtures: declaraciones inline en el test de ops con def-type/NodeShape;
  (6) la fila D-G-operacional anota ''implementado'' con el commit.'
# ISO 8601 timestamp
created_at: '2026-12-16T00:03:58Z'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-12-16T00:05:46Z'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-valor-operacional-de-g-como-sh-validationreport-por-contexto

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261216-000351/context-review/task-valor-operacional-de-g-como-sh-validationreport-por-contexto/preflight/d182f6219fb085e731fe840bd63f57871be8c87db77e02382f56d873a3efe408/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Contrato fijado: (7) contexto = el :context kimun de la proposición (grafo nombrado urn:kimun:context:<ctx> del mapeo turtle), por defecto el de la propia proposición; (1) un shape cubre el hecho (R A B) si apunta a A (sh:targetNode A o sh:targetClass de un tipo de A, con subclases) y tiene un sh:property con sh:path R; (2) :false si hay al menos un resultado sh:Violation con focusNode A y resultPath R; Warning/Info no lo vuelven false y se devuelven en :results; varios → :false con todos; (3) solo lectura: el test compara el conteo de proposiciones antes/después; (4) op SDK (operational-value prop-id) y (operational-value prop-id {:context c}) → {:value :true|:false|:unknown :results [...] :shapes [...]}, entrada de catálogo categoría query; (5) fixtures: declaraciones inline en el test de ops con def-type/NodeShape; (6) la fila D-G-operacional anota 'implementado' con el commit.
