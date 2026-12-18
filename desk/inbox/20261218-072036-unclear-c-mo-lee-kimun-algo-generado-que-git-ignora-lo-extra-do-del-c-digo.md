---
sldb:
  by: agent
  at: '2026-12-18T10:20:54Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: unclear
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-18T07:20:36'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Cómo lee kimun algo generado que git ignora (lo extraído del código)

_Describe the incoming message with enough evidence to triage._

specIR, plan modelo-coherente, M2c (borrador: specir desk/drawer/plans/modelo-coherente/m2c-borrador.md). Lo que se extrae del código se recalcula en cada pasada y no debe versionarse. Pero file-scope (components/ops/src/kimun/ops/workspace.cljc:35) dice que los readers solo ven git ls-files, así que un archivo ignorado no existe para ellos.

Dos preguntas:
(1) Un archivo de declaraciones bajo kimun/ que git ignora (p. ej. kimun/specir/extraido.clj, escrito por una pasada de extracción), ¿se carga igual, o también queda fuera?
(2) Si queda fuera, ¿cuál es la forma prevista de que kimun lea algo generado y no versionado? Por ejemplo, una entrada en kimun.include.edn que lo marque como generado, o una carpeta de kimun para lo derivado.

Mientras no lo sepamos, specIR no mueve lo extraído fuera de git.
