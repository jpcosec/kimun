---
sldb:
  by: agent
  at: '2026-12-18T11:00:36Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-18T08:00:30'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Compilar EARL (W3C) como vocabulario, para el aspecto de testeo de specIR

_Describe the incoming message with enough evidence to triage._

specIR, plan modelo-coherente, M4: cada aspecto del software se modela con el vocabulario del W3C cuando existe (decisión de JP del 2026-12-18). Para testeo, ese vocabulario es EARL, Evaluation and Report Language (https://www.w3.org/TR/EARL10-Schema/, namespace http://www.w3.org/ns/earl#): earl:TestCase, earl:Assertion, earl:TestResult, earl:outcome, earl:passed y earl:failed, earl:subject y earl:test. kimun hoy no lo trae: la lista de vocab tiene canon, dcat, dc, dcterms, foaf, geo, oa, odrl, org, owl, prov, qudt, rdf, rdfs, schema, scxml, sh, sioc, skos, time, vann y vcard. Pido compilarlo como los demás (vocab.earl). Mientras no esté, el aspecto de testeo de specIR queda en espera, igual que el aspecto API espera que Hydra no pierda expects, returns y supportedOperation.
