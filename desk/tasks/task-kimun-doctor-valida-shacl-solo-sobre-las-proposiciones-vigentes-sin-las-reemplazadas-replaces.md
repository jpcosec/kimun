---
sldb:
  by: agent
  at: '2026-12-22T18:44:00Z'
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

components/doctor (armado del grafo para shapes), components/rdf/src/kimun/rdf/shapes (si el filtro va allí), tests de components/doctor y components/rdf. Reproducción: kimun/domain.clj declara (s/spec-status op-ok s/por-implementar); kimun next op-ok --advance --event implement escribe la proposición nueva con :replaces.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.doctor.doctor-test
- bb test kimun.rdf.shapes-test

## Done When

_Name the observable condition that makes the task complete._

Test que reproduce el caso (estado declarado, avanzado con :replaces) y que el doctor no reporta shapes/Violation; bb lint, bb test kimun.doctor.doctor-test y bb test kimun.rdf.shapes-test en verde.
