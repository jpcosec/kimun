FILE:desk/tasks/task-un-sh-node-que-falla-no-reporta-la-forma-anidada-como-resultado-propio.md
---
sldb:
  by: agent
  at: '2026-12-22T20:51:28Z'
  authority: generated
  via: save_document_payload
id: task-un-sh-node-que-falla-no-reporta-la-forma-anidada-como-resultado-propio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-093253-alert-un-sh-node-que-falla-reporta-tambi-n-la-forma-anidada-shacl-dice-uno-solo.md@73df0ca8
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Un sh/node que falla no reporta la forma anidada como resultado propio

## Rationale

_Explain why this task exists or the business driver behind it._

Alerta de specIR (2026-12-18): con (sh/node PieceNotDeprecated) dentro de la forma NoDependencyOnADeprecatedPiece, kimun da dos Violation (la correcta sobre piece-backend y otra de más sobre piece-legacy). Según SHACL Core §4.7.1 el resultado es uno solo; la forma anidada no agrega resultados (a lo sumo sh:detail). Eso hace parecer que estar deprecada ya es una violación.

## Goal

_Describe the concrete result this task must produce._

Los hallazgos de una forma usada por sh/node (y por sh/or, sh/not y sh/and) no salen como resultados propios del reporte; el resultado único tiene el foco y el valor correctos y como sourceShape la propiedad de la forma externa.

## Scope

_State what is in scope and what is out of scope._

adapters/semantic/kimun_semantic/ops.py (validate_op, armado del reporte), adapters/semantic/tests/test_reason_validate.py, components/rdf/test/kimun/rdf/shapes_test.cljc. Fuera de alcance: exponer sh:detail en el reporte. Reproducción: piece-backend depends-on piece-legacy, con (owl/deprecated piece-legacy true).

## Implementation Path

_Outline the expected implementation route or affected surface._

Cambio de código solo en validate_op: hoy recorre todo sujeto de tipo sh:ValidationResult, así que incluye el que pySHACL anida en sh:detail del resultado de sh:node. Recorrer solo los objetos de sh:result del sh:ValidationReport; lo de sh:detail se descarta. source_shape no cambia de criterio: si la propiedad es un nodo blanco, validate_op ya la nombra por la forma externa que la contiene. shapes_test.cljc solo gana un test; no hay cambio en Clojure.

Formas del test: PieceNotDeprecated es un sh:NodeShape sin target con sh:not [ sh:property [ sh:path owl:deprecated ; sh:hasValue true ] ]. NoDependencyOnADeprecatedPiece es un sh:NodeShape con sh:targetClass Piece y sh:property [ sh:path depends-on ; sh:node PieceNotDeprecated ]. Datos: piece-backend de clase Piece, piece-backend depends-on piece-legacy, piece-legacy owl:deprecated true. Se espera un resultado: foco piece-backend, path depends-on, valor piece-legacy, source_shape NoDependencyOnADeprecatedPiece.

Para los otros tres, la misma forma externa cambiando sh:node por sh:or ( PieceNotDeprecated ), sh:and ( PieceNotDeprecated ) y sh:not [ sh:property [ sh:path owl:deprecated ; sh:hasValue true ] ], en el test de Python (en Clojure las listas RDF son de otra tarea). Medido el 2026-12-22 con pySHACL directo: sh:node da 2 resultados y 1 por sh:result; sh:or, sh:and y sh:not ya dan 1.

## Validation

_List the checks required before this task can close._

- bb lint
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests/test_reason_validate.py
- bb test kimun.rdf.shapes-test

## Done When

_Name the observable condition that makes the task complete._

Test con la forma del caso: exactamente un resultado (foco piece-backend, valor piece-legacy); idem con sh/or, sh/not y sh/and; bb lint y bb test kimun.rdf.shapes-test en verde.

FILE:instruccion
Cold-bundle de la tarea task-un-sh-node-que-falla-no-reporta-la-forma-anidada-como-resultado-propio: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
