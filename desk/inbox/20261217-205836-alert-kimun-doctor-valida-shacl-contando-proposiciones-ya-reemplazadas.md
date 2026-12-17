---
sldb:
  by: agent
  at: '2026-12-17T23:58:43Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: alert
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-17T20:58:36'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# kimun doctor valida SHACL contando proposiciones ya reemplazadas

_Describe the incoming message with enough evidence to triage._

Reproducción (specIR, 2026-12-17). Viene de un test de kimun-plugin-specir, rama mc-m6b: test_a_deskops_notice_takes_an_element_to_implemented.

1. kimun/domain.clj declara (s/spec-status op-ok s/por-implementar). 2. kimun next op-ok --advance --event implement escribe en kimun/specir/onto.clj (specir.onto/spec-status op-ok specir.onto/implementado), con :replaces apuntando a la proposición anterior. 3. kimun next op-ok responde state specir.onto/implementado, que está bien. 4. kimun doctor da shapes/Violation 'More than 1 values on op-ok -> spec-status' (specir.onto/SpecStatusIsKnown, sh:maxCount 1).

O sea: next usa solo las proposiciones vigentes (principio 7), pero el grafo de datos que valida el SHACL del doctor también incluye las reemplazadas. Esperado: el doctor valida solo las vigentes, y una máquina con estado declarado y después avanzado no viola maxCount 1.

Sin el estado inicial en domain.clj, next falla con 'has no state in any state machine'. Por eso no hay forma de evitarlo desde el lado del plugin.

El log completo está en specIR: runs/repro/kimun-doctor-cuenta-reemplazados.log, con los dos archivos .clj, la salida de next y los findings del doctor.
