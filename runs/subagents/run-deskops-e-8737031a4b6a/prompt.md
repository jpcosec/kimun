# Tarea task-la-base-publicada-guarda-la-relacion-y-el-contexto-como-entidades-y-nada-en-edn-opaco-por-proposicio para executor

Agente: deskops-e-8737031a4b6a
Rama: deskops/deskops-e-8737031a4b6a
Copia de trabajo: .worktrees/deskops-e-8737031a4b6a
run_dir: runs/subagents/run-deskops-e-8737031a4b6a

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T04:57:20Z'
  authority: generated
  via: create_document
id: task-la-base-publicada-guarda-la-relacion-y-el-contexto-como-entidades-y-nada-en-edn-opaco-por-proposicio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-grafo-publicado-crab.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/medir.clj
- docs/v2/drafts/diseno-database-datomic.md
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

# La base publicada guarda la relación y el contexto como entidades, y nada en EDN opaco por proposición

## Rationale

_Explain why this task exists or the business driver behind it._

Hoy en la base en disco :prop/r y :prop/context son strings, y lo que los atributos no reconstruyen (el :iri de un término, literales no string, :source) va en :prop/extra-edn y :anchoring/extra-edn, fuera del alcance de una consulta. Es el primer corte del plan del grafo contextual (T1 = D1 + D6a en docs/v2/drafts/diseno-grafo-publicado-crab.md): sin él no se puede predicar sobre una relación o un contexto ni leer la base publicada con refs nativas.

## Goal

_Describe the concrete result this task must produce._

La base que escribe graph-store tiene :prop/r y :prop/context como refs a la entidad del término, las relaciones y los contextos declarados como entidades (:rel/*, :context/*), :prop/source en vez de :prop/source-file, y atributos para lo que hoy cae en extra-edn; abrir un proyecto devuelve el mismo grafo de mapas que antes.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/database (esquema y schema-version), components/graph-store (escribir y leer la base), sus tests, y lo que haga falta en datom-mapping solo si lo comparten. Fuera: la vista :mem de graph-query y translate (es T4/A1); la cabeza, cas y retractEntity (T2); RAB, fuente/revisión/ocurrencia, jerarquía de contextos y cualquier atributo de sentido o verdad (decisiones abiertas de JP: el esquema no fija ninguna).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-grafo-publicado-crab.md §2, §3 (tabla del esquema: filas Nodo, Relación, Contexto y CRAB), §4 D1 y D6, §7 y §8.2-8.3, y runs/research/2026-12-28-crab-datomic/medir.clj (crab-schema ya probado). Cambiar el esquema de components/database/src/kimun/database/core.cljc y subir schema-version; una base con versión anterior se aparta y se rehace desde los archivos, como ya pasa cuando no abre. En components/graph-store/src/kimun/graph_store/stored.cljc: escribir r y contexto como refs (lookup por :entity/id del término; lo no declarado crea la entidad sin más datos), sacar relaciones y contextos de :blob/* a entidades, dar atributo a cada cosa que hoy va a extra-edn (medido en este repo: :source, :a y :b con :iri o literal no string) y borrar :prop/extra-edn y :anchoring/extra-edn; leer de vuelta al mismo mapa. Tests primero: ida y vuelta del grafo de este repo o de un fixture con término con :iri, literal numérico, booleano y vector, contexto sin declarar y relación sin declarar; una consulta Datalog directa sobre la base que una proposición con su relación por ref; apertura de una base de versión anterior.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.database kimun.graph-store kimun.datom-mapping
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los tests nuevos pasan; el grafo leído de la base es igual al escrito (ida y vuelta) para los casos listados; no queda ningún atributo extra-edn en el esquema ni en src; una consulta sobre la base une proposición y relación por ref; una base de la versión anterior se rehace sin error.

## Contexto

References:
- docs/v2/drafts/diseno-grafo-publicado-crab.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/medir.clj
- docs/v2/drafts/diseno-database-datomic.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
