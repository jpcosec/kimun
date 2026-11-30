---
sldb:
  by: agent
  at: '2026-11-30T15:13:42Z'
  authority: generated
  via: save_document_payload
# review-<task>-<kind>-<n>
id: review-task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados-preflight-1
# preflight | bundle | reproduction | goldens | owner | node | evidence
kind: preflight
# kind evidence only: tests | commit | atom | materialization | document | external
fact: ''
# kind evidence only: what the producer verified, one item per line
value: ''
# doc:<Model>:<id> or empty for reviews of plan nodes
subject: doc:TaskCodeDoc:task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados@sha256:9a32998e36bbe30cde57df8edff1a1921ff6f9866ba98cbd91b8db4c240bfd56
# <plan>/dag.yaml#node:<ID>; empty when subject names a document
subject_ref: ''
# RuntimeProfileDoc name or "human"
engine: runtime-pi-deepseek-flash
actor: kimun
# Run evidence directory under runs/, relative to the project root
run_dir: runs/subagents/20261130-151016/context-review/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados/preflight/355f2f0f5fe72287d1e20a865412872d4479f7a7963ff6ced42705c9bd038512/attempt-1
input_sha256: 355f2f0f5fe72287d1e20a865412872d4479f7a7963ff6ced42705c9bd038512
# preflight/bundle: SHA-256 of the input with the TaskDoc replaced by its __contract__ digest
contract_sha256: 8be4b6f43a00cbbb223a55fe82fc7ac8ff2f2654eb02c22a73bb085abe72eb02
output_sha256: f8471b5c977472a6fba18e35936c27348b72704282f1a9584ce2baee1c924c48
# pending | accepted | rejected | incomplete
verdict: accepted
reason: 'Aclaraciones vinculantes, derivables del repo: (1) las 15 son las de runs/research/2026-11-30-vocabularios/fuentes.sha256
  (dcat dcterms odrl org owl prov qudt rdfs rdf schema time foaf geo sioc skos); (2)
  orden de triples = orden lexicográfico de las líneas N-Triples; (3) la versión del
  compilador es una constante pública compiler-version en kimun.lib.rdf.vocab, empezando
  en "1", que se sube cuando cambia la salida para la misma entrada; (4) si la copia
  de /tmp existe pero no coincide, se baja de la URL; si ninguna coincide se usa la
  bajada y se registra el sha256 nuevo en sources.edn y en el REPORT; (5) URL equivalente
  = otra URL del mismo editor que sirve el mismo vocabulario (mismo IRI de ontología),
  anotada en sources.edn; (6) ~20 namespaces: regla de AGENTS.md, el ejecutor lista
  los elegidos en la evidencia; (7) vocab check sin p revisa los 18.'
# ISO 8601 timestamp
created_at: '2026-11-30T15:10:37.170424+00:00'
# ISO 8601 timestamp, empty while pending
disposed_at: '2026-11-30T15:13:42.201600+00:00'
disposed_by: kimun
# e.g. system:deskops
tags: []
---

# Preflight review of task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados

## Summary

_Summarize what was reviewed and the evidence this receipt records._

preflight review; engine runtime-pi-deepseek-flash; evidence under runs/subagents/20261130-151016/context-review/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados/preflight/355f2f0f5fe72287d1e20a865412872d4479f7a7963ff6ced42705c9bd038512/attempt-1.

## Disposition

_Record the verdict rationale and who disposed of the review._

Verdict accepted: Aclaraciones vinculantes, derivables del repo: (1) las 15 son las de runs/research/2026-11-30-vocabularios/fuentes.sha256 (dcat dcterms odrl org owl prov qudt rdfs rdf schema time foaf geo sioc skos); (2) orden de triples = orden lexicográfico de las líneas N-Triples; (3) la versión del compilador es una constante pública compiler-version en kimun.lib.rdf.vocab, empezando en "1", que se sube cuando cambia la salida para la misma entrada; (4) si la copia de /tmp existe pero no coincide, se baja de la URL; si ninguna coincide se usa la bajada y se registra el sha256 nuevo en sources.edn y en el REPORT; (5) URL equivalente = otra URL del mismo editor que sirve el mismo vocabulario (mismo IRI de ontología), anotada en sources.edn; (6) ~20 namespaces: regla de AGENTS.md, el ejecutor lista los elegidos en la evidencia; (7) vocab check sin p revisa los 18.
