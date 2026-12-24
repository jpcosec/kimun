---
sldb:
  by: agent
  at: '2026-12-24T04:11:04Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: alert
# e.g., other_repo
sender_project: kimun
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-24T01:10:54'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# render de Markdown: un ítem '--' se vuelve una línea separadora

_Describe the incoming message with enough evidence to triage._

Un párrafo '--' como primer bloque de un ítem de lista se rinde '- --', que Markdown lee como thematic break: parse(render(a)) != a. Reproduce en main 4ff7c9e0 con {:type :list :children [{:type :item :children [{:type :paragraph :text "--"}]}]} anidada dos niveles. Lo encontró parse-render-identity (components/markdown/test/kimun/markdown/roundtrip_test.cljc) con la semilla 1798085140795; por ser casos al azar, la suite falla solo a veces. Falta escapar ese texto al rendir.
