---
sldb:
  by: agent
  at: '2026-12-15T23:31:39Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T20:31:38'
# open | closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# search: title-props no lee :b como string suelto

_Describe the incoming message with enough evidence to triage._

Probado e04dab5c en tutor_apoe (spike/kimun-legos 7a80be1): la sesión ya acepta generated por miembros y clojure.string; kimun search --class apos.onto/KnowledgeAtom da hit@1 0.80, hit@5 1.00, MRR 0.89 (n=20). Pero :title sigue igual al id: el paquete declara (dcterms/title atom (str titulo)) y kimun declare read muestra esa proposición con "b": "<texto>" (string suelto), mientras title-props en components/ops/src/kimun/ops/sdk/corpus.cljc solo toma (:literal b) o (:term b). Pedido: aceptar también (string? b).
