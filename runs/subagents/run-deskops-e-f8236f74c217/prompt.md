# Tarea task-kimun-muestra-sus-publicaciones-cuales-hay-como-estaba-el-grafo-en-una-y-que-cambio-entre-dos-y-la-a para executor

Agente: deskops-e-f8236f74c217
Rama: deskops/deskops-e-f8236f74c217
Copia de trabajo: .worktrees/deskops-e-f8236f74c217
run_dir: runs/subagents/run-deskops-e-f8236f74c217

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T06:30:37Z'
  authority: generated
  via: create_document
id: task-kimun-muestra-sus-publicaciones-cuales-hay-como-estaba-el-grafo-en-una-y-que-cambio-entre-dos-y-la-a
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-linea-base.md
- docs/v2/tests/agente-nuevo/preguntas.md
- docs/v2/tests/agente-nuevo/resultado-base.md
- docs/v2/drafts/diseno-grafo-publicado-crab.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# kimun muestra sus publicaciones: cuáles hay, cómo estaba el grafo en una y qué cambió entre dos, y la ayuda lo dice

## Rationale

_Explain why this task exists or the business driver behind it._

En la prueba del agente nuevo (runs/agente-nuevo/2026-12-28-linea-base.md) un agente sin contexto no pudo contestar 5 de 16 preguntas (3, 4, 5, 6 y parte de 12) porque «publicación» no existe en nada de lo que kimun dice de sí mismo: ningún comando acepta una publicación y no hay diff entre dos. La base ya guarda una transacción por publicación con su lote y su cabeza (T2), pero nadie la lee. Son los nodos B1 (mínimo), B2 y B3 del plan.

## Goal

_Describe the concrete result this task must produce._

Desde la CLI y el SDK se puede: listar las publicaciones de un proyecto (orden, lote, commit que vio, cuándo); consultar las proposiciones y sus fuentes como estaban en una publicación; y pedir qué afirmaciones y qué respaldos aparecieron y desaparecieron entre dos publicaciones, con el archivo que lo causó. La ayuda de primer nivel lo nombra con la palabra «publicación».

## Scope

_State what is in scope and what is out of scope._

Dentro: components/database (lectura as-of e history por lote, exportar lo que haga falta en la interface), un comando de CLI y su forma en el SDK, su entrada en la ayuda y en el catálogo del SDK, docs/v2/06-superficies-y-cli.md, y tests. Lee la base publicada directamente; no migra d-q ni graph-query (eso es A1, otra tarea). Fuera: with y what-if; validar reglas en una publicación pasada (pregunta 6: decir en el informe qué faltaría); conservar la historia cuando la base se rehace (decisión B4 de JP: la ayuda del comando dice que la historia empieza cuando se creó la base); atributos de sentido o verdad.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-linea-base.md, docs/v2/tests/agente-nuevo/preguntas.md (3, 4, 5, 6, 12) y docs/v2/tests/agente-nuevo/resultado-base.md, docs/v2/drafts/diseno-grafo-publicado-crab.md §4 B1-B3 y §8.5, y el código actual de components/database/src/kimun/database/core.cljc (head, publish!, :pub/batch, :pub/head) y components/graph-store. Comprobar primero, con docs/v2/tests/agente-nuevo/armar.sh, que la base del proyecto de ejemplo guarda tres publicaciones (una por revisión); si armar.sh no publica una por revisión o la base no las conserva, arreglar la causa y decirlo. Tests primero: en database, publicaciones listadas en orden con su lote y commit, lectura as-of de una, y diferencia entre dos igual a la diferencia de conjuntos de sus as-of (altas y bajas de proposiciones y de sus fuentes o anchorings); en la CLI, sobre un proyecto temporal con tres publicaciones como el del ejemplo. Una publicación se nombra por número de orden, por lote o por prefijo del commit que vio (:pub/head); un nombre desconocido da un error con salida deliberada que lista las que hay. La salida de «qué cambió» habla de afirmaciones (relación, sujeto, objeto, contexto) y de fuentes (archivo y parte), no de ids sueltos. Mirar cómo se registran un comando y su ayuda (kimun --help, eval '(help)', (sdk-catalog)) y dejar la entrada donde un recién llegado la ve en la primera pantalla.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.database kimun.graph-store kimun.command kimun.cli kimun.errors kimun.sdk
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los tests nuevos pasan; sobre el proyecto de ejemplo armado con armar.sh, los comandos nuevos contestan las preguntas 3, 4 y 5 de preguntas.md con la respuesta esperada y la parte de 12 que pregunta desde cuándo y en qué se apoyaba (pegar comando y salida en el informe); kimun --help nombra las publicaciones.

## Contexto

References:
- runs/agente-nuevo/2026-12-28-linea-base.md
- docs/v2/tests/agente-nuevo/preguntas.md
- docs/v2/tests/agente-nuevo/resultado-base.md
- docs/v2/drafts/diseno-grafo-publicado-crab.md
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
