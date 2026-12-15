---
sldb:
  by: agent
  at: '2026-12-15T21:30:57Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T18:02:07'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T18:30:57'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# generated por miembros: path-fn sin acceso a lo leído

_Describe the incoming message with enough evidence to triage._

Probado 97334dc0 en tutor_apoe (spike/kimun-legos 6064d34): las 94 páginas de átomos pasan a (generated (files …) path-fn receta), generate --check 315/315, y un átomo nuevo aparece como missing con sus 3 ramas antecesoras differs. Funciona. Límite: path-fn recibe solo la ruta del miembro, así que las 151 relaciones child_of (ruta relations/child_of--HIJO--PADRE.md) y las 47 ramas derivadas siguen como literales: su ruta depende del padre, que está en el frontmatter, no en la ruta. Pedido: que path-fn pueda recibir lo leído del miembro (p.ej. (path-fn member props) o el ask), o una variante (generated (files …) (fn [ask] [[ruta receta] …])) que devuelva varias salidas por miembro.
