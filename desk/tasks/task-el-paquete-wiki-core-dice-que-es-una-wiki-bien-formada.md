---
sldb:
  by: agent
  at: '2026-12-26T16:08:08Z'
  authority: generated
  via: create_document
id: task-el-paquete-wiki-core-dice-que-es-una-wiki-bien-formada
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

# El paquete wiki/core dice qué es una wiki bien formada

## Rationale

_Explain why this task exists or the business driver behind it._

JP pidió el 2026-12-26 poder crear un paquete de wiki en kimun y poblarlo, a partir del método de las wikis de wittgenstein y antonia-lab. Se trae el método, sin nombres, datos ni código de esos proyectos. Legos lo puebla y lo usa.

## Goal

_Describe the concrete result this task must produce._

Con wiki/core cargado se declaran conceptos, páginas, afirmaciones y evidencia, las formas dicen qué está mal y las consultas dicen qué falta.

## Scope

_State what is in scope and what is out of scope._

Dentro: el paquete wiki/core de anillo 1 con sus clases, relaciones, formas W1 a W11 y consultas missing, unsupported, conflicts, stale y uses-of, según los nombres acordados en el reparto con legos; sus tests y la documentación. Fuera: la ida y vuelta con Markdown, los experimentos, y cualquier valor de verdad o de sentido (D-G sigue sin decidir): lo que no tiene evidencia vigente se llama sin respaldo.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) kimun pkg new. 2) Clases y relaciones reusando skos, prov, dcterms, rdfs y rdf. 3) Formas SHACL con su código en el mensaje. 4) Consultas con el mecanismo que kimun ya tenga para paquetes. 5) Un corpus inventado que cumple todo y una mutación por forma.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El corpus de ejemplo no viola ninguna forma, cada mutación viola justo la suya, y las cinco consultas responden lo esperado sobre él.
