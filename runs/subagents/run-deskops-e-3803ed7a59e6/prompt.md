# Tarea task-una-publicacion-se-escribe-en-una-sola-transaccion-con-la-cabeza-esperada-comprobada-adentro-y-lo-qu para executor

Agente: deskops-e-3803ed7a59e6
Rama: deskops/deskops-e-3803ed7a59e6
Copia de trabajo: .worktrees/deskops-e-3803ed7a59e6
run_dir: runs/subagents/run-deskops-e-3803ed7a59e6

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T05:52:26Z'
  authority: generated
  via: create_document
id: task-una-publicacion-se-escribe-en-una-sola-transaccion-con-la-cabeza-esperada-comprobada-adentro-y-lo-qu
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-grafo-publicado-crab.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/medir.clj
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Una publicación se escribe en una sola transacción, con la cabeza esperada comprobada adentro, y lo quitado no deja entidades a medias

## Rationale

_Explain why this task exists or the business driver behind it._

Hoy publish! compara la cabeza bajo un candado de la JVM y parte una publicación grande en varias transacciones: quitar un archivo de 1116 proposiciones son 6 transacciones y deja 1116 entidades con :prop/id y sin :prop/r (medido en docs/v2/drafts/diseno-grafo-publicado-crab.md §8.4). Es el corte T2 (A3 + A4) del plan del grafo contextual; de él dependen «qué cambió» entre publicaciones, la consulta como estaba y validar antes de publicar.

## Goal

_Describe the concrete result this task must produce._

publish! escribe cada publicación en una transacción que comprueba la cabeza esperada con :db/cas y lleva un lote único; las bajas usan :db/retractEntity; solo la primera carga, que no cabe en una transacción, va por fases y la cabeza se mueve en la última; un lector de lo publicado nunca ve una publicación a medias.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/database (publish!, cabeza, lote) y components/graph-store (prop-ops y lo que arma la publicación), sus tests, y los consumidores directos de publish! si cambia su contrato. Fuera: quién, por qué y actividad en la transacción (T3/B1); que d-q lea la base (T4/A1); with y what-if (T8); limpiar nodos que ya nadie nombra (decisión de JP: se quedan, como hoy). Se usa :db/cas, lo recomendado por el diseño por portable; si JP elige función de transacción es otro cambio.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-grafo-publicado-crab.md §3 (filas Cabeza y Publicación), §4 A3 y A4, §6 (decisiones 2 y 3) y §8.4, y runs/research/2026-12-28-crab-datomic/medir.clj y txfn/ (cas, lote único y retractEntity ya probados). Tests primero en components/database y components/graph-store: dos publicaciones sobre la misma cabeza, la segunda da :database/conflict y no deja datoms; el mismo lote dos veces devuelve la publicación ya aceptada y no escribe; tras quitar un archivo ninguna entidad queda con :prop/id y sin :prop/r, y una proposición que nombraba a otra quitada como A o B no queda con la ref colgando (se rechaza la baja o se quita, lo que el núcleo ya garantice: comprobarlo y decirlo); una primera carga mayor que el tope de una transacción se escribe por fases y un lector as-of de la cabeza ve la cabeza anterior hasta la última fase; abrir tras una carga interrumpida muestra la cabeza anterior. Después el cambio: entidad cabeza (:head/key, :head/t, :head/batch), :pub/batch único en la transacción, cas sobre la cabeza, retractEntity en prop-ops, y borrar max-tx-items, phase, el marcador publishing/complete? y gone para proposiciones, sin dejar el locking como única defensa. schema-version sube si el esquema cambia. Medir en este repo, con un script en el directorio de la corrida, la publicación que quita resources/kimun/vocab/sh.clj: cuántas transacciones y cuántas entidades a medias, antes y después.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.database kimun.graph-store kimun.session.publication kimun.workspace.database-fidelity kimun.errors
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los tests nuevos pasan; la baja de un archivo en este repo es una transacción y deja 0 entidades a medias; no quedan max-tx-items, phase ni el marcador publishing en src; dos publicaciones sobre la misma cabeza no pierden cambios.

## Contexto

References:
- docs/v2/drafts/diseno-grafo-publicado-crab.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/medir.clj

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
