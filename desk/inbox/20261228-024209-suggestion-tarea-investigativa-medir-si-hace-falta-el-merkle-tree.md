---
sldb:
  by: agent
  at: '2026-12-28T05:42:40Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: kimun
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-28T02:42:09'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Tarea investigativa: medir si hace falta el Merkle tree

_Describe the incoming message with enough evidence to triage._

**Es una tarea investigativa: se cierra con una respuesta medida, no con código.**

Origen: JP, 2026-12-28: «ahora con lo del grafo y datomic/sparqul y wea; será necesario el merkle tree?». Pidió dejarla en el drawer.

**Preguntas.** 1) ¿El árbol actual (`kimun.kernel.merkle`, usado en workspace y watermark) aporta algo sobre comparar las listas de archivos? 2) ¿D8 de `desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md` necesita guardar un árbol por revisión, o basta con huella por archivo y por pedazo anclado, más el commit de git? Ver también «Merkle y granularidad» en `kimun-spec-grafo-contextual.md`.

**Hipótesis, sin medir.** El servicio igual recorre todos los archivos y ya tiene en memoria el estado de cada uno, así que el árbol no evita trabajo. Git ya comparte lo que no cambia entre commits. Datomic guarda la historia del grafo, pero no ve el disco. Las huellas por archivo y por ancla no están en duda.

**Qué medir.** En un repo grande: recorrer, armar el árbol y comparar, contra comparar las listas. Para D8: comparar dos revisiones de documentos largos con y sin árbol, y el espacio que ocupa cada opción.

**Lista cuando** hay un informe con las medidas y una recomendación para cada pregunta, y la decisión de JP sobre D8 está anotada en el plan. Fuera: cambiar código o el plan. Si el árbol actual sobra, sacarlo es otra tarea.
