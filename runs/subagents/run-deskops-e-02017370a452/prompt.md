# Tarea task-disenar-y-medir-como-un-grafo-rdf-cualquiera-queda-escrito-en-kimun-y-vuelve-igual para executor

Agente: deskops-e-02017370a452
Rama: deskops/deskops-e-02017370a452
Copia de trabajo: .worktrees/deskops-e-02017370a452
run_dir: runs/subagents/run-deskops-e-02017370a452

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T16:39:07Z'
  authority: generated
  via: create_document
id: task-disenar-y-medir-como-un-grafo-rdf-cualquiera-queda-escrito-en-kimun-y-vuelve-igual
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/bateria-lenguajes-formales.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-reglas-por-contexto.md
- docs/v2/00-nucleo.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Diseñar y medir cómo un grafo RDF cualquiera queda escrito en kimun y vuelve igual

## Rationale

_Explain why this task exists or the business driver behind it._

kimun languages falla RDF en los niveles 1 y 2 y OWL RL en los dos, por tres cosas del único traductor de RDF a proposiciones (el compilador de vocabularios): solo escribe una afirmación si su predicado está declarado propiedad (0 de 8 del caso de RDF; ana escribe libro en el de OWL), un mismo IRI nombrado en dos grafos queda como dos términos distintos (vocab.g1/ana y vocab.g2/ana), y el nombre del grafo no vuelve (urn:kimun:context:vocab.g1 por http://example.org/g1). Es el nodo L2a del plan y está en estado diseño: antes de tocar código hay que saber qué opciones hay, qué rompe cada una y qué le toca decidir a JP.

## Goal

_Describe the concrete result this task must produce._

Un borrador en docs/v2/drafts/ que, para cada uno de los tres defectos, reproduce el hallazgo, dice por qué pasa (archivo y línea), mide las opciones sobre los casos de la batería y sobre los vocabularios que kimun ya trae, dice qué tests y qué ids cambian con cada una, recomienda una y separa lo que es decisión de JP de lo que no. Termina con el orden de cortes de código que saldrían.

## Scope

_State what is in scope and what is out of scope._

Dentro: el borrador, y scripts de medición con sus salidas en runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta/. Fuera: tocar código del producto, de la batería o de sus casos; decidir la identidad de un término entre contextos o la jerarquía de contextos (son de JP: se dejan como decisiones con sus opciones medidas); el nivel 3 de cualquier lenguaje.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/bateria-lenguajes-formales.md §4.1 y §8, los casos en resources/kimun/battery/rdf y owlrl y sus comprobaciones en components/language-battery, el compilador en components/vocabulary, el export en components/rdf y export-rdf, y docs/v2/00-nucleo.md y 14-juego-del-lenguaje.md sobre a qué pertenece un término y un hecho. Reproducir con kimun languages. Para medir una opción sin tocar el producto, un script que llama a las mismas funciones con la variante (como hizo runs/research/2026-12-28-crab-datomic/reglas-por-contexto/medir.clj). Medir también el costo: cuántas proposiciones y cuántos términos cambian de id en los vocabularios que kimun trae, y qué tests de la suite cambiarían de resultado.

## Validation

_List the checks required before this task can close._

- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe con las medidas y sus salidas versionadas, cada opción dice qué da en los casos de RDF y OWL RL de la batería, y las decisiones de JP están listadas con opciones y una recomendación.

## Contexto

References:
- docs/v2/drafts/bateria-lenguajes-formales.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-reglas-por-contexto.md
- docs/v2/00-nucleo.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
