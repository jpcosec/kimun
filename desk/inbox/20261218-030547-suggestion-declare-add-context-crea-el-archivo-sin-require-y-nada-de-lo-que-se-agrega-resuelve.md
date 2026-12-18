---
sldb:
  by: agent
  at: '2026-12-18T06:05:53Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-18T03:05:47'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# declare add --context crea el archivo sin :require, y nada de lo que se agrega resuelve

_Describe the incoming message with enough evidence to triage._

Visto en specIR M3b (scripts/migrate.sh, e8a4fac9). kimun declare add --to kimun/specir/conocimiento.clj --context specir.conocimiento 'FORM' crea el archivo con un (ns specir.conocimiento) vacío. Entonces una forma como (rdf/type x specir.onto/Decision) o (dcterms/title x "...") no resuelve rdf/, dcterms/ ni specir.onto/, y se rechaza. migrate.sh lo rodea así: crea el archivo con una forma semilla, completa el ns con kimun edit --expected-hash y quita la semilla con declare remove. Pido que --context acepte los requires (por ejemplo --require vocab.rdf --require specir.onto), o que los infiera de los prefijos de la forma. Dos cosas más del mismo uso: (1) cada declare add evalúa el proyecto entero, unos 5 s, y migrate.sh mete las formas de un átomo en un (do ...) para que entren juntas; si eso no es el uso previsto, una forma de agregar varias formas por llamada ayudaría. (2) Un término que empieza con dígito (001-x) se lee como número; migrate.sh conserva un prefijo.
