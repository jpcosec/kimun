---
sldb:
  by: agent
  at: '2026-12-30T18:18:44Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: kimun
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-30T15:16:21'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Pedido de legos (2026-12-30), sin apuro. El manifiesto de un paquete ace

_Describe the incoming message with enough evidence to triage._

Pedido de legos (2026-12-30), sin apuro. El manifiesto de un paquete acepta :migrators en :provides (components/pkg/src/kimun/pkg/manifest.cljc línea 19, anillo 4), pero nada los ejecuta: hoy es una promesa que no se cumple. Caso real: una relación de un paquete pasó de texto a término y un proyecto que ya la tenía escrita dejó de abrir con el paquete nuevo; legos lo resolvió por su cuenta al actualizar un espacio, con copia previa y apartando lo que no se puede convertir. Falta diseñar: cuándo corre (un comando explícito, no al abrir), que muestre antes qué líneas cambiaría, que quede como actividad reversible, y qué hace con lo que no puede convertir. Si no se va a hacer, el manifiesto debe rechazar :migrators.
