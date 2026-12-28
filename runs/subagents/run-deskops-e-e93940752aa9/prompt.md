# Tarea task-redisenar-como-kimun-juzga-la-coherencia-un-solo-grafo-el-choque-se-resuelve-por-contexto para executor

Agente: deskops-e-e93940752aa9
Rama: deskops/deskops-e-e93940752aa9
Copia de trabajo: .worktrees/deskops-e-e93940752aa9
run_dir: runs/subagents/run-deskops-e-e93940752aa9

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T17:30:03Z'
  authority: generated
  via: create_document
id: task-redisenar-como-kimun-juzga-la-coherencia-un-solo-grafo-el-choque-se-resuelve-por-contexto
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-reglas-por-contexto.md
- docs/v2/00-nucleo.md
- docs/v2/14-juego-del-lenguaje.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Rediseñar cómo kimun juzga la coherencia: un solo grafo, el choque se resuelve por contexto

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-29, registrado en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, «Corrección de JP sobre el contexto») corrigió el planteo de D9: no se trata de qué hechos «ve» una regla ni de contextos que se ven entre sí. Hay un solo grafo que tiene que ser coherente; lo que choca se resuelve, y el contexto es la manera de resolverlo: una cosa es cierta según el discurso en que se habla. El contexto es una taxonomía de discursos, es tan contexteable como cualquier hecho, y un hecho puede responder a varios contextos a la vez. Eso ya está en docs/v2/00-nucleo.md 4.4 y en docs/v2/14-juego-del-lenguaje.md (P4, «Consecuencia de P4», §6 conflicto lógico) y el borrador docs/v2/drafts/diseno-reglas-por-contexto.md no lo usó: mide bien el defecto y recomienda sobre un modelo equivocado.

## Goal

_Describe the concrete result this task must produce._

Un borrador nuevo en docs/v2/drafts/ que parte de lo que JP dijo y de lo que 00-nucleo y 14 ya fijan, y contesta con medidas sobre el ejemplo y sobre este repo: (1) qué hace hoy kimun y en qué se aparta (juzga mezclando contextos; informa una violación en vez de un conflicto a resolver; un hecho tiene un solo contexto; el contexto es un nombre, no un término del que se predica); (2) qué significa «coherente dentro de un contexto» con los datos que hay: qué hechos valen en un discurso (los dichos en él y, si la taxonomía lo dice, los de los discursos que lo contienen), y de dónde sale hoy esa taxonomía, si de algún lado; (3) cómo se representa un hecho que responde a varios contextos, con las opciones y su costo en ids; (4) qué es un conflicto: su forma (14 §6 ya propone una), dónde vive, y las resoluciones (separar en contextos, corregir o retractar con historia), mostradas sobre las tres publicaciones del ejemplo; (5) qué contesta cada comando de hoy (check, validate-shapes, doctor, operational-value) bajo ese modelo; (6) el orden de cortes de código y qué de eso espera la capa G o una decisión de JP.

## Scope

_State what is in scope and what is out of scope._

Dentro: el borrador, scripts de medición y sus salidas en runs/research/2026-12-28-crab-datomic/coherencia-por-contexto/, y una nota al inicio de docs/v2/drafts/diseno-reglas-por-contexto.md que diga que su recomendación quedó reemplazada y por cuál borrador. Fuera: tocar código del producto; cerrar decisiones de JP (se listan con opciones); la capa G (sentido y verdad: J1 sigue abierta, y el borrador no fija ninguna de sus dos lecturas).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer primero, enteros: la sección «Corrección de JP sobre el contexto» de desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md desde donde se habla de CRAB, docs/v2/00-nucleo.md, docs/v2/14-juego-del-lenguaje.md (§1 P3, P4, P13, P14; §3; §4; §6; §16) y docs/v2/drafts/capa-g-dudas.md. Después docs/v2/drafts/diseno-reglas-por-contexto.md y sus scripts en runs/research/2026-12-28-crab-datomic/reglas-por-contexto/, que se pueden reusar para medir. El borrador empieza con una sección corta, «El modelo, en mis palabras», que JP pueda corregir en dos minutos: si esa sección está mal, lo demás no sirve. Cada afirmación sobre lo que kimun hace hoy sale de una medida o de archivo y línea. Donde 00-nucleo o 14 ya deciden algo, se cita y no se vuelve a abrir. El ejemplo de docs/v2/tests/agente-nuevo/ (QA dice SAML, Producción dice OAuth; en la segunda publicación QA dice los dos) es el caso guía: bajo el modelo, la tercera publicación es coherente, la segunda tiene un conflicto dentro de QA, y hay que mostrar cómo se vería y cómo se resolvería.

## Validation

_List the checks required before this task can close._

- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe, abre con el modelo en una página, muestra el ejemplo en sus tres publicaciones bajo el modelo, lista las decisiones de JP con opciones y termina con el orden de cortes; el borrador anterior remite a él.

## Contexto

References:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-reglas-por-contexto.md
- docs/v2/00-nucleo.md
- docs/v2/14-juego-del-lenguaje.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
