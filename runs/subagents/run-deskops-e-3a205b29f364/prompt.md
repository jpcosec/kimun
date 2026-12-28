# Tarea task-g1-reescribir-el-spec-de-la-capa-g-sobre-sentido-y-verdad-leyendo-wittgenstein-crab-y-el-grafo-conte para executor

Agente: deskops-e-3a205b29f364
Rama: deskops/deskops-e-3a205b29f364
Copia de trabajo: .worktrees/deskops-e-3a205b29f364
run_dir: runs/subagents/run-deskops-e-3a205b29f364

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T04:28:15Z'
  authority: generated
  via: create_document
id: task-g1-reescribir-el-spec-de-la-capa-g-sobre-sentido-y-verdad-leyendo-wittgenstein-crab-y-el-grafo-conte
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/capa-g-dudas.md
- kimun-spec-grafo-contextual.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-g1-leer-las-fuentes-y-reescribir-el-spec-de-la-capa-g.md@eb0324d0ef6c42e3277098acea91d331edb0393e
---

# G1: reescribir el spec de la capa G sobre sentido y verdad, leyendo wittgenstein, CRAB y el grafo contextual

## Rationale

_Explain why this task exists or the business driver behind it._

La capa G quedó en dudas el 2026-10-08 (docs/v2/drafts/capa-g-dudas.md): el spec 15 se escribió sin leer las fuentes y sobre el eje «afirmación», que JP corrigió. El plan del grafo contextual no puede guardar sentido, verdad, justificaciones ni verificaciones sin este spec.

## Goal

_Describe the concrete result this task must produce._

Spec de la capa G reescrito sobre sentido × verdad tras leer el paper del dueño, /home/jp/proyectos/wittgenstein (incl. matrix-shrdlu-spec) y el Tractatus, integrando lo ya decidido (valor operacional SHACL, 24/31/35 sobre PROV/ODRL), la propuesta del grafo contextual y lo que la conversación del 2026-12-28 dice de CRAB.

## Scope

_State what is in scope and what is out of scope._

Solo documento: docs/v2/drafts/spec-capa-g.md. Revisar runs/research/2026-10-08/spec15/ como borrador previo. Fuera: tocar código; decidir por JP lo que el spec deje abierto.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/capa-g-dudas.md, runs/research/2026-10-08/spec15/, kimun-spec-grafo-contextual.md (sección 2, estado y verdad), runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md (desde CRAB en adelante), desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md (fase G) y runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md (sentido, verdad y respaldo). Leer en /home/jp/proyectos/wittgenstein (solo lectura) la representación semántica, sentido, verdad y estados, la doble militancia de R, CRAB en el espacio compartido y matrix-shrdlu-spec/specs. Escribir el spec: sentido (sinnvoll, sinnlos, unsinnig) y verdad (anclado, derivado) como ejes separados; qué reemplaza a :proposed y a las decisiones 24, 31 y 35; retirado, desconocido y falso; composición y justificación; verificación y su alcance; contradicción; cómo se guarda cada cosa en la base. Cerrar con la lista de decisiones que necesita JP, cada una con sus opciones.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/spec-capa-g.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Spec G1 en docs/v2/drafts/ con las fuentes citadas por ruta y la lista de decisiones para el dueño; lo aprueba JP.

## Contexto

References:
- docs/v2/drafts/capa-g-dudas.md
- kimun-spec-grafo-contextual.md
- runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
