FILE:desk/tasks/task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir.md
---
sldb:
  by: agent
  at: '2026-12-22T22:27:07Z'
  authority: generated
  via: save_document_payload
id: task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-080030-suggestion-compilar-earl-w3c-como-vocabulario-para-el-aspecto-de-testeo-de-specir.md@73df0ca8
depends_on:
- task-compilar-hydra-core-como-vocab-hydra-y-seguir-rdfs-subclassof-hasta-rdf-property-en-vocab-compile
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

# Compilar EARL (W3C) como vocab.earl para el aspecto de testeo de specIR

## Rationale

_Explain why this task exists or the business driver behind it._

specIR modela cada aspecto con el vocabulario del W3C cuando existe (decisión de JP 2026-12-18); para testeo es EARL (http://www.w3.org/ns/earl#). kimun no lo trae y el aspecto de testeo de specIR está en espera.

## Goal

_Describe the concrete result this task must produce._

kimun trae vocab.earl compilado como los demás vocabularios, con earl:TestCase, earl:Assertion, earl:TestResult, earl:outcome, earl:passed, earl:failed, earl:subject y earl:test, y su fila en docs/v2/17-estandares.md.

## Scope

_State what is in scope and what is out of scope._

resources/kimun/vocab: earl.clj, sources/earl.ttl, sources.edn y packages/earl/pkg.edn; kimun/vocab.clj (compiled-from); components/rdf/test/kimun/rdf/vocab_test.cljc; los conteos de paquetes que fijan components/pkg/test/kimun/pkg/resolver_test.cljc y bases/cli/test/kimun/cli/pkg_test.cljc, que suben en uno; docs/v2/17-estandares.md. El compilador no se toca. Fuera de alcance: usar EARL para los resultados de tests de kimun.

## Implementation Path

_Outline the expected implementation route or affected surface._

Igual que vocab.hydra. 1) La fuente es https://www.w3.org/ns/earl.rdf, que trae xml:base vacío (sus términos quedan sin IRI absoluta): se lee con rdflib con la base http://www.w3.org/ns/earl y se guarda como Turtle en sources/earl.ttl, con las mismas ternas; sources.edn lo dice en :note. El prefijo owl de esa fuente no lleva #, así que su cabecera dice owlOntology y owlversionInfo: se deja tal como se publica, y owlversionInfo queda informada en :lost. 2) earl.clj lo escribe kimun vocab compile, no se edita; pkg.edn sigue el formato de packages/hydra/pkg.edn. 3) El test lee resources/kimun/vocab/earl.clj: las relaciones declaradas son 9 (assertedBy, info, mainAssertor, mode, outcome, pointer, result, subject, test) y el texto declara como términos TestCase, Assertion, TestResult, passed y failed. bin/kimun vocab check carga vocab.earl y compara sus ternas con la fuente por isomorfía de grafos. 4) La fila va en docs/v2/17 §2 (Validar), tras las de SHACL: cómo se describe el resultado de un test, estado compilado, y guion en la columna de lo que reemplaza.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.rdf.vocab-test
- bb test kimun.cli.pkg-test kimun.cli.vocab-test kimun.pkg
- bin/kimun vocab check

## Done When

_Name the observable condition that makes the task complete._

vocab.earl cargable con los términos del Goal y verificado por test; bin/kimun vocab check sin diferencias; fila de EARL en docs/v2/17; todas las líneas de Validation en verde.

FILE:instruccion
Cold-bundle de la tarea task-compilar-earl-w3c-como-vocab-earl-para-el-aspecto-de-testeo-de-specir: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
