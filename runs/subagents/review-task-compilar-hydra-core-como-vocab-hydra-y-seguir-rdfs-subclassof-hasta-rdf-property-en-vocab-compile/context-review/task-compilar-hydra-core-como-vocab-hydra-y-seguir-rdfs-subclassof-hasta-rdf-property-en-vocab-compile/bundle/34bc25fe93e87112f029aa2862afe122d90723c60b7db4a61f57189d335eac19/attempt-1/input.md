FILE:desk/tasks/task-compilar-hydra-core-como-vocab-hydra-y-seguir-rdfs-subclassof-hasta-rdf-property-en-vocab-compile.md
---
sldb:
  by: agent
  at: '2026-12-22T22:23:08Z'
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

kimun vocab compile sobre Hydra Core produce vocab.hydra con las 42 relaciones (no 25), incluidas las cinco centrales; el compilador sigue rdfs:subClassOf hasta las clases de propiedad de RDF y OWL; docs/v2/17-estandares.md gana su fila de estándar de API.

## Scope

_State what is in scope and what is out of scope._

components/rdf/src/kimun/rdf/vocab.cljc y su test components/rdf/test/kimun/rdf/vocab_test.cljc; resources/kimun/vocab: hydra.clj, sources/hydra.ttl, sources.edn y packages/hydra/pkg.edn; kimun/vocab.clj (compiled-from); los conteos de paquetes que fijan los tests de components/pkg y bases/cli; docs/v2/17-estandares.md. Fuera de alcance: leer JSON-LD en vocab compile, y que kimun serve publique su propia API con Hydra (tarea posterior).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) classify-properties en vocab.cljc sigue rdfs:subClassOf de forma transitiva, solo con los triples de la propia fuente y sin caer en ciclos: una instancia de una subclase de una de las 12 clases de property-class-iris es relación, y su :kind sale de la clase a la que llega (subclase de owl:ObjectProperty da :object; hydra:Link, subclase de rdf:Property, da :property). 2) La fuente es core.jsonld de https://www.w3.org/ns/hydra/core pasada una vez a Turtle con rdflib y guardada en sources/hydra.ttl, isomorfa al original; sources.edn lo dice en :note. 3) hydra.clj lo escribe kimun vocab compile, no se edita. pkg.edn sigue el formato de packages/oa/pkg.edn. 4) Pérdidas evaluadas: rdfs:domain y rdfs:range no se pierden al ser relaciones sus sujetos y estar vocab.rdfs; schema:domainIncludes y rangeIncludes se pierden porque Hydra usa http://schema.org/ y vocab.schema es https://schema.org/; se aceptan, igual que vs:term_status y cc:*, y quedan informadas en :lost. 5) Los demás vocabularios se recompilan y se mira git diff: solo schema.clj abrevia tres IRI de Hydra con las mismas ternas, y se deja como estaba para que no dependa de vocab.hydra. Test: triples a mano con subclase directa, transitiva, de owl:ObjectProperty y un ciclo de subclases, que se corta y no da relación; y que hydra.clj declara 42 relaciones con las cinco centrales. bin/kimun vocab check carga vocab.hydra y compara sus ternas con la fuente. La fila del doc va en la tabla de §1, tras la de DCAT, con sus cuatro columnas: qué describe, que no cubre CLI ni MCP, y estado compilado.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf.vocab-test
- bb test kimun.cli.vocab-test kimun.pkg
- bin/kimun vocab check

## Done When

_Name the observable condition that makes the task complete._

vocab.hydra compilado y cargable con expects, returns, supportedOperation, supportedProperty y apiDocumentation; test que fija que una subclase de rdf:Property se emite como relación; fila de Hydra en docs/v2/17; bb lint y bb test kimun.rdf.vocab-test en verde.

FILE:instruccion
Cold-bundle de la tarea task-compilar-hydra-core-como-vocab-hydra-y-seguir-rdfs-subclassof-hasta-rdf-property-en-vocab-compile: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
