---
sldb:
  by: agent
  at: '2026-12-17T17:58:05Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: kimun
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-17T14:58:03'
# open | closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Ontologia de lenguaje controlado: leer y escribir declaraciones como frases (tipo Rabbit)

_Describe the incoming message with enough evidence to triage._

Pedido del dueño 2026-12-17: «Dejalo en drawers para kimun, es una ontologia mas». No es trabajo inmediato.

Idea: un lenguaje natural controlado, en español, para declarar ontologia. Se modela como una ontologia/paquete mas (las formas de frase y los signos de cada relacion son declaraciones), no como un parser aparte en el nucleo.

Referencia: Hart, Johnson y Dolbear, «Rabbit: Developing a Control Natural Language for Authoring Ontologies», ESWC 2008, https://doi.org/10.1007/978-3-540-68234-9_27
