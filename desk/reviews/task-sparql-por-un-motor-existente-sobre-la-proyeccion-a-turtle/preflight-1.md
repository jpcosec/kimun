---
sldb:
  by: agent
  at: '2026-11-30T15:16:37Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle@sha256:6982f7b520591d962cf46bd15bd968e920601e225004dd24f9a542b12248cf2c
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261130-151447/context-review/task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle/preflight/06e81f44043a0caa0e18044cfc42afb215be0a2befe07cec84994f080c2163fe/attempt-1
input_sha256: 06e81f44043a0caa0e18044cfc42afb215be0a2befe07cec84994f080c2163fe
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: a4d475d34abb5f77d5473489cf57e6c4e37e958de393f7369ff7fa5032ae6d2e
output_sha256: e1d103d6b9321e859a6e7eea063814b092b9f4f0dfa13c15f30b4582ffa18b85
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Aclaraciones vinculantes: (1) N-Quads ordenadas = orden lexicográfico de
  líneas; (2) :limit solo corta :rows de SELECT, después de la consulta; ASK, CONSTRUCT
  y DESCRIBE no se cortan; (3) :contexts es un set de nombres de contexto (strings),
  los mismos de kimun.lib.rdf.turtle/compile-db; nil = todos, incluido kimun.provenance;
  el grafo por defecto es la unión de los incluidos; (4) --context C es un nombre
  de contexto, repetible; QUERY y -f a la vez -> :cli/usage; (5) la caché es del proceso
  adaptador, un solo Store (el último), y el adaptador atiende en serie su stdin,
  sin concurrencia; (6) ~20 namespaces: regla de AGENTS.md, lista en la evidencia;
  (7) actualización = la consulta falla como consulta y su primera palabra clave tras
  PREFIX/BASE es INSERT, DELETE, LOAD, CLEAR, CREATE, DROP, COPY, MOVE, ADD o WITH
  -> read-only; los :semantic/* son los del contrato de la tarea del compilador Turtle
  (unavailable, timeout, process-died, parse-error, bad-request, unknown-op).'
# ISO 8601 timestamp
created_at: '2026-11-30T15:15:10.662113+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-30T15:16:36.484511+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261130-151447/context-review/task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle/preflight/06e81f44043a0caa0e18044cfc42afb215be0a2befe07cec84994f080c2163fe/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Aclaraciones vinculantes: (1) N-Quads ordenadas = orden lexicográfico de líneas; (2) :limit solo corta :rows de SELECT, después de la consulta; ASK, CONSTRUCT y DESCRIBE no se cortan; (3) :contexts es un set de nombres de contexto (strings), los mismos de kimun.lib.rdf.turtle/compile-db; nil = todos, incluido kimun.provenance; el grafo por defecto es la unión de los incluidos; (4) --context C es un nombre de contexto, repetible; QUERY y -f a la vez -> :cli/usage; (5) la caché es del proceso adaptador, un solo Store (el último), y el adaptador atiende en serie su stdin, sin concurrencia; (6) ~20 namespaces: regla de AGENTS.md, lista en la evidencia; (7) actualización = la consulta falla como consulta y su primera palabra clave tras PREFIX/BASE es INSERT, DELETE, LOAD, CLEAR, CREATE, DROP, COPY, MOVE, ADD o WITH -> read-only; los :semantic/* son los del contrato de la tarea del compilador Turtle (unavailable, timeout, process-died, parse-error, bad-request, unknown-op).
