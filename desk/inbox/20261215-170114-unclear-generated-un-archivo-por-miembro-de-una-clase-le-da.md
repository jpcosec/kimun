---
sldb:
  by: agent
  at: '2026-12-15T20:10:23Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: unclear
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T17:01:14'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T17:10:23'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# generated: un archivo por miembro de una clase leída

_Describe the incoming message with enough evidence to triage._

Desde tutor_apoe (spike/kimun-legos, paquete apos que genera kbs/apos-kimun desde desk/atoms). Para generar un .md por átomo hubo que escribir 315 (generated RUTA RECETA) literales: en el contexto de declaraciones list-files/read-file son stubs (components/declare/src/kimun/declare/declare.cljc:846-847) y (files …) no se expande al evaluar, así que un doseq solo recorre miembros declarados a mano, no los que salen de un (reading (files "desk/atoms/**/*.md") …). Consecuencia: un átomo nuevo no se genera ni lo detecta declare generate --check hasta agregar su línea a mano. Propuesta: (generated (files patrón) ruta-fn receta) o generación por miembros de una clase, resuelta después de las readings. Otros hallazgos del mismo spike: (1) en el sci de declaraciones [clojure.string :as str] da declare/unknown-context; (2) parse-long y Long/parseLong dan declare/unresolved; (3) cada receta recibe (:propositions ask) completo (~2.5k) y con tope de 10 s una receta mal indexada se cuelga en silencio hasta declare/timeout; (4) models check acepta pero el roundtrip nunca es byte a byte (153/153 yaml-or-section-normalization).
