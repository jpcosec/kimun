# Tarea task-disenar-y-medir-como-la-base-publicada-pasa-a-ser-el-grafo-lectura-tiempo-especulacion-y-esquema-cra para executor

Agente: deskops-e-1ad211f572b7
Rama: deskops/deskops-e-1ad211f572b7
Copia de trabajo: .worktrees/deskops-e-1ad211f572b7
run_dir: runs/subagents/run-deskops-e-1ad211f572b7

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T04:27:48Z'
  authority: generated
  via: create_document
id: task-disenar-y-medir-como-la-base-publicada-pasa-a-ser-el-grafo-lectura-tiempo-especulacion-y-esquema-cra
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- docs/v2/drafts/diseno-database-datomic.md
- kimun-spec-grafo-contextual.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Diseñar y medir cómo la base publicada pasa a ser el grafo: lectura, tiempo, especulación y esquema CRAB

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-28): hay ideas de Datomic y CRAB que kimun no está usando. Hoy Datomic Local es un respaldo del grafo de mapas: las consultas corren sobre una copia en memoria, la historia no se lee, with no se usa, la relación y el contexto son strings y la procedencia va en EDN opaco (runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md).

## Goal

_Describe the concrete result this task must produce._

Un borrador que diga, para las fases A a D del plan, qué esquema queda, en qué orden se corta y cuánto cuesta, con medidas sobre las proposiciones reales de este repo.

## Scope

_State what is in scope and what is out of scope._

Dentro: docs/v2/drafts/diseno-grafo-publicado-crab.md y scripts de prueba en runs/research/2026-12-28-crab-datomic, sobre una copia temporal. Fuera: tocar código del producto; la capa G (sentido y verdad) y la batería de lenguajes formales, que tienen su tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (fases A, B, C y D), runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md, runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md, docs/v2/drafts/diseno-database-datomic.md y kimun-spec-grafo-contextual.md, y comprobar en el código cada punto de runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md que el diseño use. Probar con com.datomic/local sobre las proposiciones reales: d-q y pull contra la base en disco con refs nativas para r, a, b y contexto (filas iguales a graph-query, tiempos, memoria); qué cambió entre dos publicaciones con history o since; with para validar antes de publicar; la cabeza esperada dentro de la transacción (cas o función de transacción); noHistory para lo calculado. Por cada nodo A1–A5, B1–B6, C1–C2 y D1–D8: qué cambia, qué se borra, de qué depende, cómo se valida y qué decisión de JP necesita. Decir qué cruza con las tareas abiertas de sesión de solo lectura, valor ilegible y embeddings.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/diseno-grafo-publicado-crab.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe, con el comando y la salida de cada medida, el orden de cortes como lista de tareas escribibles y las decisiones de JP separadas.

## Contexto

References:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- docs/v2/drafts/diseno-database-datomic.md
- kimun-spec-grafo-contextual.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
