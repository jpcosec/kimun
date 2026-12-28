# Tarea task-kimun-doctor-diagnostica-la-instalacion-y-kimun-check-sin-nombre-revisa-la-base-de-conocimiento para executor

Agente: deskops-e-44a885372e87
Rama: deskops/deskops-e-44a885372e87
Copia de trabajo: .worktrees/deskops-e-44a885372e87
run_dir: runs/subagents/run-deskops-e-44a885372e87

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T18:43:35Z'
  authority: generated
  via: create_document
id: task-kimun-doctor-diagnostica-la-instalacion-y-kimun-check-sin-nombre-revisa-la-base-de-conocimiento
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-contexto-como-propiedades.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/06-superficies-y-cli.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# kimun doctor diagnostica la instalación, y kimun check sin nombre revisa la base de conocimiento

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-29, desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md «Segunda precisión de JP sobre el contexto», pregunta 5): doctor está mal planteado, porque una cosa es diagnosticar la instalación y otra la estructura e integridad de la base de conocimiento. Medido en docs/v2/drafts/diseno-contexto-como-propiedades.md §6: de sus once comprobaciones, nueve son de la base y dos de la instalación; no comprueba el pod, el Python del motor de reglas, la versión ni el residente; en un directorio vacío sin proyecto contesta «ok» con código 0; y con el Python ausente informa shapes/engine-error con código 3, igual que una regla rota. Es el corte 1 de ese diseño y no espera ninguna decisión.

## Goal

_Describe the concrete result this task must produce._

kimun doctor corre en cualquier directorio y contesta solo sobre la instalación: versión, pod, Python y librerías del motor de reglas, base local (legible, versión de esquema, base vieja apartada), residente, y si está parado en un proyecto de kimun; sus códigos de salida no usan el de una regla rota. kimun check sin nombre revisa la base de conocimiento con las comprobaciones que hoy hace doctor, agrupadas en estructura, respaldo y reglas, con los mismos hallazgos y los mismos códigos que hoy da doctor para ellos; si falta un componente de la instalación lo dice y remite a kimun doctor. Nada se pierde: toda comprobación de hoy queda en una de las dos mitades, y kimun check NAME sigue como está.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/doctor, el comando check, su ayuda (primera pantalla, help doctor, help check), docs/v2/06-superficies-y-cli.md, los consumidores dentro del repo (hooks, bb.edn, scripts, CI, tests, el lanzador de la prueba del agente nuevo si usa doctor) y tests. Fuera: cambiar qué juzga una regla o con qué hechos (sigue mezclando contextos, y la ayuda lo sigue diciendo); el código propio para choques pendientes (decisión de JP); choques como dato; cualquier atributo de sentido o verdad.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-contexto-como-propiedades.md §6 entero, con su tabla de comprobaciones y sus medidas (runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/salida/doctor-r3.txt), y la sección de JP en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md. Tests primero: un directorio vacío no contesta «ok» sin decir que no hay proyecto; el Python ausente sale en doctor como componente faltante y no como regla rota; el pod ausente se informa; cada hallazgo que hoy da doctor sobre el ejemplo y sobre este repo sale igual en check. Buscar quién llama a kimun doctor en el repo y moverlo a lo que corresponda. El componente command está en el tope de tamaño del lint: lo nuevo va en el componente dueño.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.doctor kimun.cli kimun.command kimun.surface kimun.shacl kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Sobre un directorio vacío, kimun doctor dice que la instalación está completa y que no hay proyecto; sobre el ejemplo, kimun check da los hallazgos que antes daba doctor, agrupados; con KIMUN_SEMANTIC_PYTHON apuntando a nada, doctor lo informa como componente faltante; la ayuda de primera pantalla nombra las dos cosas.

## Contexto

References:
- docs/v2/drafts/diseno-contexto-como-propiedades.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/06-superficies-y-cli.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
