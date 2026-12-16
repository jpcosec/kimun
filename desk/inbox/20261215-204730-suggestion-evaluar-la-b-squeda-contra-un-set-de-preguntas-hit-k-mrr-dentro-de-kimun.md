---
sldb:
  by: agent
  at: '2026-12-16T00:52:09Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T20:47:30'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T21:52:08'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Evaluar la búsqueda contra un set de preguntas (hit@k, MRR) dentro de kimun

_Describe the incoming message with enough evidence to triage._

Desde tutor_apoe. Para comparar kimun search con el selector actual del tutor medí con un script propio en /tmp (no debería existir: es un wrapper sobre el CLI). Pedido: que kimun lo haga, p.ej. kimun search --eval FILE [--k N] [--class C] o una op del SDK, leyendo un YAML con questions: [{id, question, expected_atom_ids, expected_tags?}] (formato real: tutor_apoe benchmarks/apos_questions.yaml y apos_questions_hard.yaml; expected_atom_ids vacío = fuera de cobertura, no cuenta para hit@k) y respondiendo por pregunta {id rank top} y agregado {n hit@1 hit@k MRR tag_hit@k}, más las preguntas fuera de cobertura con su score máximo (debería ser bajo). Línea base medida hoy en spike/kimun-legos 7a80be1 (~/Upla/tutor_apoe.wt/spike-kimun-legos) con --class apos.onto/KnowledgeAtom: n=20 hit@1 0.80 hit@5 1.00 MRR 0.89; difíciles con átomo esperado n=6 hit@1 0.67 hit@5 0.83 MRR 0.75. Referencia del tutor (benchmarks/results.json, k=5): heurístico .45/.80/.58, embeddings .75/.85/.79.
