---
sldb:
  by: agent
  at: '2026-12-22T18:42:55Z'
  authority: generated
  via: save_document_payload
id: task-compilar-hydra-core-como-vocab-hydra-y-seguir-rdfs-subclassof-hasta-rdf-property-en-vocab-compile
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-111314-suggestion-hydra-como-est-ndar-para-describir-apis-en-todos-nuestros-sistemas.md@73df0ca8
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

# Compilar Hydra Core como vocab.hydra y seguir rdfs:subClassOf hasta rdf:Property en vocab compile

## Rationale

_Explain why this task exists or the business driver behind it._

Decisión de JP 2026-12-17: Hydra es el vocabulario estándar para describir APIs en todos nuestros sistemas. kimun no trae ningún estándar de API (docs/v2/17) y su compilador de vocabularios pierde las propiedades centrales de Hydra (expects, returns, supportedOperation, supportedProperty, apiDocumentation) porque están tipadas como hydra:Link / hydra:TemplatedLink, subclases de rdf:Property.

## Goal

_Describe the concrete result this task must produce._

kimun vocab compile sobre Hydra Core produce vocab.hydra con las 42 relaciones (no 25), incluidas las cinco centrales; el compilador sigue rdfs:subClassOf hasta rdf:Property; docs/v2/17-estandares.md gana su fila de estándar de API. Se evalúa si importan rdfs:domain, rdfs:range y schema:domainIncludes que hoy se pierden.

## Scope

_State what is in scope and what is out of scope._

components/rdf/src/kimun/rdf/vocab.cljc, resources/kimun/vocab (hydra.clj y su fuente, convertida de core.jsonld a Turtle porque el W3C solo publica JSON-LD y el compilador lee Turtle o RDF/XML), components/rdf/test/kimun/rdf/vocab_test.cljc, docs/v2/17-estandares.md. Fuera de alcance: que kimun serve publique su propia API con Hydra (tarea posterior).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf.vocab-test

## Done When

_Name the observable condition that makes the task complete._

vocab.hydra compilado y cargable con expects, returns, supportedOperation, supportedProperty y apiDocumentation; test que fija que una subclase de rdf:Property se emite como relación; fila de Hydra en docs/v2/17; bb lint y bb test kimun.rdf.vocab-test en verde.
