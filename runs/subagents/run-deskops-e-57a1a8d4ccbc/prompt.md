# Tarea task-disenar-como-una-regla-de-un-contexto-se-evalua-sobre-los-hechos-de-ese-contexto para executor

Agente: deskops-e-57a1a8d4ccbc
Rama: deskops/deskops-e-57a1a8d4ccbc
Copia de trabajo: .worktrees/deskops-e-57a1a8d4ccbc
run_dir: runs/subagents/run-deskops-e-57a1a8d4ccbc

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T06:40:42Z'
  authority: generated
  via: create_document
id: task-disenar-como-una-regla-de-un-contexto-se-evalua-sobre-los-hechos-de-ese-contexto
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-linea-base.md
- docs/v2/tests/agente-nuevo/resultado-base.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Diseñar cómo una regla de un contexto se evalúa sobre los hechos de ese contexto

## Rationale

_Explain why this task exists or the business driver behind it._

En la prueba del agente nuevo (runs/agente-nuevo/2026-12-28-linea-base.md, preguntas 8 y 13) kimun dice que QA viola su regla de modo único porque Producción dice otra cosa: check --context qa, doctor y validate-shapes validan los hechos de todos los contextos juntos, y el contexto solo elige qué reglas corren. Es el nodo D9 del plan, y contradice el principio de que un hecho vale bajo un contexto.

## Goal

_Describe the concrete result this task must produce._

Un borrador que diga qué hechos ve una regla declarada en un contexto, con las opciones medidas sobre el proyecto de ejemplo y sobre este repo, el cambio mínimo de código para cada una y lo que decide JP.

## Scope

_State what is in scope and what is out of scope._

Dentro: docs/v2/drafts/diseno-reglas-por-contexto.md y scripts de prueba en runs/research/2026-12-28-crab-datomic. Fuera: tocar código del producto; decidir la jerarquía de contextos (D4) o cualquier cosa de sentido y verdad.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-linea-base.md, docs/v2/tests/agente-nuevo/preguntas.md y docs/v2/tests/agente-nuevo/resultado-base.md (hallazgo principal), desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (D4, D9 y la nota de J1), docs/v2 sobre contextos y SHACL, y el código: components/shacl, components/doctor, el comando check, operational-value y adapters/semantic (cómo se arma el grafo de datos y el de formas, y dónde entra :context). Reproducir el hallazgo sobre el ejemplo armado con docs/v2/tests/agente-nuevo/armar.sh en r1, r2 y r3. Opciones a comparar, cada una con su resultado en r1/r2/r3 y en este repo (cuántas violaciones aparecen y desaparecen en doctor): (a) la regla ve solo los hechos de su contexto; (b) los de su contexto más los de contextos que declare visibles (qué dato lo declararía, sin inventar la jerarquía); (c) como hoy, con el contexto de cada hecho visible a la forma para que la regla filtre. Para cada una: qué pasa con los hechos de vocabulario (rdfs, sh) que viven en otros contextos y que las formas necesitan (targetClass, subClassOf), qué funciones cambian, qué tests existentes cambian de resultado, y cómo queda el valor operacional por hecho y contexto. Decir cuál recomiendas y por qué, y dejar la decisión a JP.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/diseno-reglas-por-contexto.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe con el hallazgo reproducido (comando y salida), las opciones con su resultado medido en el ejemplo y en este repo, el cambio de código de cada una y la decisión para JP.

## Contexto

References:
- runs/agente-nuevo/2026-12-28-linea-base.md
- docs/v2/tests/agente-nuevo/resultado-base.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
