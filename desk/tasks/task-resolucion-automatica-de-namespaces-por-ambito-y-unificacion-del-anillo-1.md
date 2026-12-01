---
sldb:
  by: agent
  at: '2026-12-01T16:53:48Z'
  authority: generated
  via: create_document
id: task-resolucion-automatica-de-namespaces-por-ambito-y-unificacion-del-anillo-1
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-manifiesto-pkg-edn-resolver-topologico-por-anillo-y-verificador-pkg-check
- task-nombres-canonicos-con-skos-y-namespace-por-store
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Resolucion automatica de namespaces por ambito y unificacion del Anillo 1

## Rationale

_Explain why this task exists or the business driver behind it._

Rechazar colisiones globales de prefijos es demasiado rigido cuando cada archivo o consulta habla un idioma dominante, y hoy lib.declare y lib.session duplican la maquinaria de evaluacion Clojure hacia Anillo 0. Diseno: docs/v2/drafts/diseno-anillos-templates-y-paquetes.md §1 y §4.

## Goal

_Describe the concrete result this task must produce._

Unificar la puerta de entrada Clojure (R A B) -> Anillo 0 hoy partida entre lib.declare y lib.session, implementar el resolvedor lexico de namespaces por ambito en 4 pasos (calificado, :vocab activo, unico en scope, ambiguedad local explicita), deduplicar paquetes con mismo :iri y desambiguar @prefix deterministicamente al exportar RDF.

## Scope

_State what is in scope and what is out of scope._

DENTRO: (1) Extraer una puerta unica compartida de evaluacion/macros Clojure (R A B) -> ops de Anillo 0 usada por src/kimun/lib/declare/declare.cljc y src/kimun/lib/session/session.cljc sin duplicar listas de simbolos reservados ni macros locales. (2) Resolvedor lexico en 4 pasos dentro del ambito (ns o contexto de consulta): calificado explicito (alias o :default-prefix de pkg.edn) -> idioma activo (:vocab en ns/consulta) -> resolucion unica entre los paquetes requeridos en scope -> error solo por ambiguedad local en ese archivo/query listando los candidatos exactos. (3) Deduplicacion de paquetes con mismo :iri/hash, rechazo duro solo si dos paquetes redefinen el mismo termino con :kind incompatible (:object vs :datatype), y compatibilidad con vocab.canon / :canon/shadowed. (4) Desambiguacion determinista de @prefix en kimun.lib.rdf.{iri,turtle} cuando dos contextos comparten :default-prefix en una misma exportacion. FUERA: cambiar identidades canonicas en kernel.base.canon o kernel.graph.db.

## Implementation Path

_Outline the expected implementation route or affected surface._

Refactorizar evaluator/macros compartidos entre lib.declare y lib.session; implementar resolvedor lexico por ambito respetando :vocab y vocab.canon; actualizar kimun.lib.rdf.{iri,turtle} para @prefix deterministas; agregar pruebas unitarias y de regresion (incluyendo compatibilidad con kimun-web bridge).

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun declare anchors
- cd prototypes/kimun-web && python3 -m pytest bridge/tests

## Done When

_Name the observable condition that makes the task complete._

lib.declare y lib.session comparten una sola puerta de entrada al Anillo 0, simbolos sin prefijo se resuelven automaticamente por :vocab/scope unico sin choques globales falsos, solo ambiguedades locales reales fallan con candidatos, y toda la suite pasa.
