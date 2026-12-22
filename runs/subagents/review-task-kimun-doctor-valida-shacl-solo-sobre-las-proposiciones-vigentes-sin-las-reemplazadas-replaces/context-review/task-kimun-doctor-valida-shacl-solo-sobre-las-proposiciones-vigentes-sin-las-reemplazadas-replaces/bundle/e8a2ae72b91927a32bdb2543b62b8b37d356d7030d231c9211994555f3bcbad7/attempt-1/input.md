FILE:desk/tasks/task-kimun-doctor-valida-shacl-solo-sobre-las-proposiciones-vigentes-sin-las-reemplazadas-replaces.md
---
sldb:
  by: agent
  at: '2026-12-22T20:52:43Z'
  authority: generated
  via: save_document_payload
id: task-kimun-doctor-valida-shacl-solo-sobre-las-proposiciones-vigentes-sin-las-reemplazadas-replaces
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-205836-alert-kimun-doctor-valida-shacl-contando-proposiciones-ya-reemplazadas.md@73df0ca8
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

# kimun doctor valida SHACL solo sobre las proposiciones vigentes, sin las reemplazadas (:replaces)

## Rationale

_Explain why this task exists or the business driver behind it._

Alerta de specIR (2026-12-17): kimun next avanza el estado escribiendo una proposición con :replaces, y next usa solo las vigentes (principio 7); pero el grafo que valida el SHACL del doctor incluye también las reemplazadas, así que una máquina con estado declarado y luego avanzado viola sh:maxCount 1 ('More than 1 values on op-ok -> spec-status').

## Goal

_Describe the concrete result this task must produce._

El grafo de datos que kimun doctor entrega a SHACL excluye las proposiciones reemplazadas por otra con :replaces; una máquina con estado declarado y luego avanzado no viola maxCount 1.

## Scope

_State what is in scope and what is out of scope._

components/rdf/src/kimun/rdf/shapes.cljc (data-graph), components/rdf/test/kimun/rdf/shapes_test.cljc, components/doctor/test/kimun/doctor/doctor_test.cljc. Fuera de alcance: el grafo de formas (shapes-graph) y export-rdf, que siguen incluyendo todo. Reproducción: kimun/domain.clj declara (s/spec-status op-ok s/por-implementar); kimun next op-ok --advance --event implement escribe la proposición nueva con :replaces.

## Implementation Path

_Outline the expected implementation route or affected surface._

En data-graph, quitar de :propositions las reemplazadas antes de compilar el grafo de datos, con kimun.support.interface.support/replaced-ids, como hace kimun.scxml.machine/standing. Así vale para toda llamada a validate-shapes (doctor, SDK y operational-value), no solo para el doctor. Medido el 2026-12-22: la sesión que abre el doctor conserva :replaces en la proposición nueva y replaced-ids devuelve la anterior, así que no hace falta pasar el dato por otro lado; la frase del docstring de check-anchors que dice lo contrario se corrige.

Test de shapes: una relación con sh:maxCount 1 y dos valores, el segundo con :replaces del primero, no da resultados; sin :replaces sigue dando la violación. Test del doctor: el mismo caso en un proyecto temporal con sus archivos .clj no reporta shapes/Violation.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.doctor.doctor-test
- bb test kimun.rdf.shapes-test

## Done When

_Name the observable condition that makes the task complete._

Test que reproduce el caso (estado declarado, avanzado con :replaces) y que el doctor no reporta shapes/Violation; bb lint, bb test kimun.doctor.doctor-test y bb test kimun.rdf.shapes-test en verde.

FILE:instruccion
Cold-bundle de la tarea task-kimun-doctor-valida-shacl-solo-sobre-las-proposiciones-vigentes-sin-las-reemplazadas-replaces: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
