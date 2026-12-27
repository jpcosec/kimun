---
sldb:
  by: agent
  at: '2026-12-27T06:00:03Z'
  authority: generated
  via: create_document
id: task-un-patron-de-archivos-con-isa-no-cuenta-como-miembro-de-la-clase-al-validar-formas
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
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

# Un patrón de archivos con isa no cuenta como miembro de la clase al validar formas

## Rationale

_Explain why this task exists or the business driver behind it._

(isa (files "decisiones/*.md") wiki/Decision) dice de qué clase son los archivos que calzan, pero la validación con SHACL trata el patrón mismo como una página de esa clase y lo informa incompleto. wiki/docs obliga por eso a declarar una isa propia.

## Goal

_Describe the concrete result this task must produce._

Con la isa de fábrica, las formas juzgan los archivos que calzan con el patrón y nunca el patrón. La proposición declarada sigue en el grafo tal como se escribió.

## Scope

_State what is in scope and what is out of scope._

components/shacl, components/rdf y la lectura de clases que usen las vistas de wiki/core y wiki/docs; docs de wiki/docs en docs/v2/06 y en el paquete.

## Implementation Path

_Outline the expected implementation route or affected surface._

Ubicar dónde el nodo files: entra al grafo de datos de SHACL y sacarlo como foco sin borrar el hecho. Después quitar de wiki/docs y de docs/v2/06 la indicación de declarar una isa propia.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests: con la isa de fábrica y un patrón, validate-shapes y wiki-missing no nombran el patrón y sí nombran un archivo incompleto que calza; el ejemplo de docs/v2/06 funciona sin isa propia.
