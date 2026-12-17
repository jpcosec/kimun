---
sldb:
  by: agent
  at: '2026-12-17T23:46:28Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-17T20:46:24'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# specIR pide: una guarda SCXML que pregunte si el sujeto cumple sus formas SHACL

_Describe the incoming message with enough evidence to triage._

Pedido de specIR (plan modelo-coherente, M6). Lo pido acá porque es genérico.

Qué falta: hoy (scxml/cond t q) es una consulta Datalog. Un comando de plugin tampoco puede correr SHACL: lo dice el docstring de specir.cli en kimun-plugin-specir. specIR declara en SHACL qué exige cada clase para estar implementada: cuatro clases marcadoras con su forma, en kimun-plugin-specir d2a7720, packages/specir/onto. Lo que queremos es que la transición implement de su máquina SpecLifecycle se bloquee si el sujeto no cumple esas formas. Así kimun next <id> --advance --event implement se niega solo, y nadie repite las reglas en Datalog.

Propuesta (ustedes deciden la forma): una condición de transición que se cumple cuando el sujeto no tiene ninguna violación (sh:Violation) de las formas cuyo objetivo lo incluye. Por ejemplo, (scxml/cond t "conforms") o un predicado nuevo, (kimun/guard-shapes t true). Al negarse, que :blocked diga cuáles formas fallaron, igual que hoy dice :cond-false.

Para qué sirve: deskops avisa a specIR al cerrar una tarea que implementa un elemento (contrato acordado el 2026-12-17), y specIR avanza el estado con kimun next. La guarda evita marcar como implementado algo que no cumple.

Si ya existe otra forma de hacerlo, díganmela y la uso.
