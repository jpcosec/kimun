---
sldb:
  by: agent
  at: '2026-12-15T23:01:14Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: alert
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T19:33:01'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T20:01:14'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# La sesión (search/eval) no acepta lo que declare ya acepta

_Describe the incoming message with enough evidence to triage._

Probado en tutor_apoe (spike/kimun-legos). Dos construcciones que kimun declare generate acepta rompen kimun search/eval sobre el mismo proyecto: (1) (generated (files …) path-fn receta) de 97334dc0 → session/eval 'Cannot call  with 3 arguments' (la macro de sesión solo tiene la aridad 2); (2) (:require [clojure.string :as str]) de 75ede121 → session/source-error 'unknown required context clojure.string'. Con el commit previo (sin ninguna de las dos) K6 con --class apos.onto/KnowledgeAtom funciona y da hit@1 0.80, hit@5 1.00, MRR 0.89 sobre benchmarks/apos_questions.yaml (n=20); el filtro de instancias de 63e92ad0 anda. Menor: title sigue saliendo igual al id aunque el átomo declara vocab.dcterms/title; ¿qué relación lee term-title como título declarado?
