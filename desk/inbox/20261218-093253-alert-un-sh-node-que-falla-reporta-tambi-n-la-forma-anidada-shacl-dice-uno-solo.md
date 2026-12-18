---
sldb:
  by: agent
  at: '2026-12-18T12:33:05Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: alert
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-18T09:32:53'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Un sh/node que falla reporta también la forma anidada (SHACL dice uno solo)

_Describe the incoming message with enough evidence to triage._

specIR, plan modelo-coherente, M4 (kimun-plugin-specir dd26dce, test_each_aspect_over_the_blog). Un sh/node que falla reporta también la forma anidada sobre el valor, como un hallazgo aparte.

Forma: (sh/NodeShape specir.onto/NoDependencyOnADeprecatedPiece {sh/targetClass Piece sh/property [{sh/path depends-on sh/node PieceNotDeprecated}]}), y PieceNotDeprecated = sh/not de {sh/property [{sh/path owl/deprecated sh/hasValue true}]}, sin target propio.
Datos: piece-backend depends-on piece-legacy, y (owl/deprecated piece-legacy true).
kimun da dos Violation:
- piece-backend, NoDependencyOnADeprecatedPiece (correcto);
- piece-legacy, PieceNotDeprecated (de más).

Según SHACL Core (sh:node, sección 4.7.1), el resultado es uno solo: foco piece-backend, valor piece-legacy, sourceShape la propiedad de la forma externa. La validación de la forma anidada no agrega resultados al reporte (a lo sumo sh:detail). Pasa lo mismo con cualquier forma auxiliar que se use por sh/node, y hace parecer que estar deprecada ya es una violación.

Pedido: que los hallazgos de una forma usada por sh/node (o sh/or, sh/not, sh/and) no salgan como resultados propios. Mientras tanto, el test de specIR afirma también ese hallazgo, con un comentario.
