---
sldb:
  by: agent
  at: '2026-12-17T05:03:23Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-17T02:03:20'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Lo que specIR necesita de kimun para juzgar un store de sldb contra su spec

_Describe the incoming message with enough evidence to triage._

kimun-plugin-specir (main 01947dd) ya juzga un store de sldb contra el spec de specIR: ontología escrita a mano (anillo 1, reglas como formas SHACL), lectores que leen .sldb/store.yaml y los Markdown de sldb tal cual (anillo 3), y kimun doctor da el veredicto (probado con el store del blog: TRUE, sh:Warning y sh:Violation donde corresponde). En el camino aparecieron cinco cosas de kimun:
1. stores ingest --from-v1 lee los shards core/documents/*.yaml, que sldb dejó de escribir el 2026-12-14: con un store actual lee 0 documentos. Los lectores sobre store.yaml + Markdown lo reemplazan para specIR; decidir si se retira o se actualiza.
2. Un def-command no puede pedir el veredicto SHACL: validate-shapes y operational-value no están en kimun.declare.gate/vocabulary-symbols, y shape-violations solo se conecta en los ganchos (session-executor con shape-fn); en un comando devuelve []. Por eso specIR sacó specir check (repetía las reglas en Datalog). Pedido: exponer validate-shapes y operational-value a los comandos de plugin.
3. kimun check A juzga cada hecho en su propio contexto. Los hechos leídos viven en specir.readers y las formas en specir.onto, así que salen unknown; con (operational-value id {:context "specir.onto"}) salen true. Pedido: kimun check A --context C.
4. Al declarar (sh/NodeShape X {...}), un vector de mapas se vuelve varios valores y no una lista RDF, así que sh:or / sh:and / sh:xone sobre formas anónimas no se pueden escribir (pyshacl: ShapeLoadError). Una lista mixta en sh:alternativePath ([t/a {sh/inversePath t/b}]) da session/bad-node. specIR lo resolvió con sh:or sobre formas con nombre.
5. El paquete instalado ~/.local/kimun-2.0.0-alpha.1 responde 'the semantic adapter is not installed: no interpreter at …/adapters/semantic/.venv/bin/python' aunque KIMUN_SEMANTIC_PYTHON apunta a un intérprete que existe y tiene pyshacl 0.40.2; el lanzador del repo (bin/kimun) sí lo encuentra.
