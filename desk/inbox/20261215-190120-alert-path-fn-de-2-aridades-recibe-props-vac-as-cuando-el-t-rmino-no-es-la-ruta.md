---
sldb:
  by: agent
  at: '2026-12-15T22:31:00Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: alert
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T19:01:20'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T19:30:59'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# path-fn de 2 aridades recibe props vacías cuando el término no es la ruta

_Describe the incoming message with enough evidence to triage._

Probado 50acaaff en tutor_apoe (spike/kimun-legos): member-props-of (components/ops/src/kimun/ops/declare.cljc) filtra por [:a :anchor :path], [:b :anchor :path] o :term igual al miembro, pero las proposiciones que produce un (reading …) cuyo sujeto es un id (p.ej. (onto/child-of atom (symbol parent)) con atom = 'atom-x') traen el archivo solo en :source {:path miembro} y :sources; no tienen :anchor. Resultado: path-fn recibe [] para los 104 child_of y las 59 ramas, todo da nil y generate --check marca 104 orphan + 47 missing. El test generate_sets_test pasa porque usa (symbol (:path doc)) como término. Pedido: que member-props-of también tome (= member (get-in p [:source :path])) o cualquier (:sources p). Dato extra: en desk/atoms/branches el archivo atom-branch-X.md tiene id branch-X, así que el id solo sale de lo leído, no de la ruta.
