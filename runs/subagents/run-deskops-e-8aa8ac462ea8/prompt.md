# Tarea task-disenar-la-bateria-de-lenguajes-formales-que-prueba-lo-que-crab-puede-expresar-y-ejecutar para executor

Agente: deskops-e-8aa8ac462ea8
Rama: deskops/deskops-e-8aa8ac462ea8
Copia de trabajo: .worktrees/deskops-e-8aa8ac462ea8
run_dir: runs/subagents/run-deskops-e-8aa8ac462ea8

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T04:28:01Z'
  authority: generated
  via: create_document
id: task-disenar-la-bateria-de-lenguajes-formales-que-prueba-lo-que-crab-puede-expresar-y-ejecutar
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- docs/v2/17-estandares.md
- docs/v2/14-juego-del-lenguaje.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Diseñar la batería de lenguajes formales que prueba lo que CRAB puede expresar y ejecutar

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-28): SHACL, OWL, SHRDLU o ELIZA son pruebas de la capacidad de CRAB; CRAB sería el lenguaje común de ellos, una especie de Lisp vectorial (runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md, último intercambio). Hoy kimun tiene los vocabularios (resources/kimun/vocab) y manda SHACL, SPARQL y OWL a un adaptador Python, pero no hay una batería que diga qué representa, qué conserva y qué ejecuta.

## Goal

_Describe the concrete result this task must produce._

Un borrador que defina la batería: por formalismo (RDF, SKOS, OWL RL, SHACL, SPARQL, SCXML, Prolog, ELIZA, SHRDLU, Lisp), qué capacidad prueba, el caso mínimo, el oráculo y cómo se mide cada uno de los tres niveles (representa, conserva el significado, ejecuta igual).

## Scope

_State what is in scope and what is out of scope._

Dentro: docs/v2/drafts/bateria-lenguajes-formales.md. Fuera: escribir los casos o tocar código; el motor matricial de wittgenstein.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (fases E y L), runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md, docs/v2/17-estandares.md, docs/v2/14-juego-del-lenguaje.md, docs/v2/tests/wittgenstein-manifest.md y resources/kimun/vocab. Mirar qué hace hoy kimun con cada formalismo (components shacl, sparql, reasoner, las máquinas SCXML, adapters/semantic) y qué hay en /home/jp/proyectos/wittgenstein sobre SHRDLU y ELIZA (solo lectura). Por formalismo: capacidad que prueba, caso mínimo con su entrada y su resultado esperado, oráculo (implementación de referencia y cómo se corre), criterio de cada nivel, qué de kimun ya lo cubre y con qué test, y qué operación del núcleo faltaría. Ordenar la batería de lo más barato a lo más caro y decir de qué nodo del plan depende cada caso.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/bateria-lenguajes-formales.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe, con un caso mínimo y un oráculo por formalismo, el estado actual de cada uno en kimun con su ruta, y el orden de la batería.

## Contexto

References:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- docs/v2/17-estandares.md
- docs/v2/14-juego-del-lenguaje.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
