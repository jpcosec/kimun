---
sldb:
  by: agent
  at: '2026-11-30T15:14:20Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl@sha256:fac46fb9e80b26740a3da11d08b14b13b2d3ef4844a739eaf9fe1782f625f338
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261130-151235/context-review/task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl/preflight/7cdb3ad98c2cdce57854719476dc4415b4b5100c2670d51f972fff20cea05965/attempt-1
input_sha256: 7cdb3ad98c2cdce57854719476dc4415b4b5100c2670d51f972fff20cea05965
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 9f10895e07c00235fdbdac237f3d0e2608846cae2e48ca7715fb58e6a65b4afd
output_sha256: 5638944b1c9ea751ab528253e2b49948f70960cc8ec86ba7dc47d2aecb409a71
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Aclaraciones vinculantes: (1) la base es main después de integrar la tarea
  de razonamiento (depends_on); (2) ~20 namespaces: regla de AGENTS.md, lista en la
  evidencia; (3) los 14 tipos son los de kimun.kernel.graph.literal; (4) los mapeos
  estándar son exactamente los listados en (E) más los canónicos title y created;
  todo otro campo es desk/<campo>, sin decidir más mapeos; (5) las violaciones SHACL
  no bloquean la tarea: cada una se clasifica como error de la forma (se corrige la
  forma) o dato real de la desk (se lista, no se toca desk/); (6) la sintaxis de marcadores
  es la de kimun.lib.models.marker; (7) se registra como views/hooks en kimun.kernel.graph.db,
  con :name :doc :spec :context :at :how :by; (8) write-projection! tiene dos aridades:
  (write-projection! path fields) y (write-projection! path fields {:expected-hash
  h :base texto}).'
# ISO 8601 timestamp
created_at: '2026-11-30T15:12:48.802004+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-30T15:14:19.213592+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261130-151235/context-review/task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl/preflight/7cdb3ad98c2cdce57854719476dc4415b4b5100c2670d51f972fff20cea05965/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Aclaraciones vinculantes: (1) la base es main después de integrar la tarea de razonamiento (depends_on); (2) ~20 namespaces: regla de AGENTS.md, lista en la evidencia; (3) los 14 tipos son los de kimun.kernel.graph.literal; (4) los mapeos estándar son exactamente los listados en (E) más los canónicos title y created; todo otro campo es desk/<campo>, sin decidir más mapeos; (5) las violaciones SHACL no bloquean la tarea: cada una se clasifica como error de la forma (se corrige la forma) o dato real de la desk (se lista, no se toca desk/); (6) la sintaxis de marcadores es la de kimun.lib.models.marker; (7) se registra como views/hooks en kimun.kernel.graph.db, con :name :doc :spec :context :at :how :by; (8) write-projection! tiene dos aridades: (write-projection! path fields) y (write-projection! path fields {:expected-hash h :base texto}).
