---
sldb:
  by: agent
  at: '2026-12-15T22:01:01Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: tutor_apoe
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-15T17:31:15'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-15T19:01:00'
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# search-terms (K6): :class no filtra instancias y title sale del id

_Describe the incoming message with enough evidence to triage._

Probado K6 (71dfe67d) sobre el paquete apos de tutor_apoe (rama spike/kimun-legos) con las preguntas de benchmarks/apos_questions.yaml: BM25 da hit@1 0.70, hit@5 1.00, MRR 0.81 (n=20), mejor que el selector actual del tutor (heurístico .45/.80/.58, embeddings .75/.85/.79). Dos límites para usarlo como explore del agente: (1) :class usa solo la jerarquía rdfs:subClassOf (kimun.graph.hierarchy), no la pertenencia de instancias (isa / rdf:type): --class apos.onto/KnowledgeAtom devuelve solo la clase, y hubo que filtrar a mano ids con '#prov-N' (entradas de procedencia) y no-átomos. Pedido: :class que incluya instancias cuyo tipo es la clase o desciende de ella. (2) :title sale de term-title (último segmento del id), no de dcterms/title ni rdfs/label; para el agente conviene el título declarado. Nota aparte: el spike definía su propia (relation isa …) como desk.clj; si hay un isa canónico del kernel para pertenencia, ¿cuál debe usar un paquete?
