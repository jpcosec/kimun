# Tarea task-la-vigencia-cuenta-lo-deprecado-vencido-o-sobreescrito-deja-de-juzgar-y-de-ser-juzgado-y-se-puede-pr para executor

Agente: deskops-e-f113f1f9c508
Rama: deskops/deskops-e-f113f1f9c508
Copia de trabajo: .worktrees/deskops-e-f113f1f9c508
run_dir: runs/subagents/run-deskops-e-f113f1f9c508

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T21:42:01Z'
  authority: generated
  via: create_document
id: task-la-vigencia-cuenta-lo-deprecado-vencido-o-sobreescrito-deja-de-juzgar-y-de-ser-juzgado-y-se-puede-pr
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

# La vigencia cuenta: lo deprecado, vencido o sobreescrito deja de juzgar y de ser juzgado, y se puede preguntar cómo estaba en una fecha

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-29, desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md): la fecha indexa contextos: esta regla está deprecada, valió mientras usábamos tal librería, vale hasta tal fecha, fue sobreescrita por otra. El corte 2 dejó esas propiedades escribibles (owl/deprecated, prov/invalidatedAtTime, kimun/validWhile, dcterms/isReplacedBy) y contestables, pero ninguna regla las lee: una regla vieja sigue juzgando para siempre y un hecho vencido sigue contando (docs/v2/drafts/diseno-contexto-como-propiedades.md §3 y el ejemplo 3 de §4.3). Además, el corte 2 encontró que declare add acepta un id abreviado dentro de una forma (prop:9010cb56fe26) y lo escribe tal cual, dejando una proposición que apunta a un id que no existe.

## Goal

_Describe the concrete result this task must produce._

Un hecho o una regla que no está vigente en la fecha de la consulta se marca así, con el porqué (cuál propiedad, escrita por quién, desde qué publicación), en q, declare about, declare sharing y check; lo no vigente no cuenta al juzgar una regla y una regla no vigente no juzga, en check, validate-shapes, operational-value y check sin nombre. Las consultas y comprobaciones aceptan una fecha («como estaba en») y sin ella usan hoy. «Vale mientras X» deja de valer cuando X deja de estar vigente o de decirse. Nada se borra: lo no vigente sigue en el grafo y en la historia, y la respuesta dice cuántos hechos quedaron fuera por vigencia. declare add expande un id abreviado al id entero cuando nombra una sola proposición, y si no nombra ninguna o nombra varias lo rechaza diciendo por qué, en vez de escribirlo.

## Scope

_State what is in scope and what is out of scope._

Dentro: la lectura de vigencia en un solo lugar (el componente dueño de las propiedades, kimun.proposition.properties o el que corresponda), su uso en los comandos y formas nombrados, la opción de fecha, declare add, la ayuda (el «not yet» de que nada lee estas propiedades pasa a decir cuáles se leen y cuáles no), docs/v2/06-superficies-y-cli.md y tests. Fuera: juzgar por contexto y el choque como dato (corte 4: las reglas siguen juzgando con los hechos de todos los contextos, menos los no vigentes); lo que pesa más y lo absoluto (corte 5); el código propio de choque pendiente; el esquema de la base; cualquier atributo de sentido o verdad (no vigente no es falso).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-contexto-como-propiedades.md §3, §4 (pasos 1 y 3) y §4.3 ejemplo 3, runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/metodologia.clj (los casos 3a a 3e y 1d a 1f son los tests de este corte, llevados al producto), y las secciones de JP en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md. Tests primero, con esos casos escritos como proyectos de prueba. La vigencia se decide en una función pura que recibe las propiedades del hecho y una fecha; la fecha de «deprecado» y de «sobreescrito por» es la publicación en que kimun vio esa propiedad (JP: el cuándo es siempre la publicación). Para que una regla no vigente no juzgue y un hecho no vigente no cuente, filtrar el grafo de datos y el de formas antes de mandarlos al motor, en components/shacl, sin cambiar qué contextos entran. El componente command está cerca del tope de tamaño del lint: lo nuevo va en el componente dueño.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.shacl kimun.proposition kimun.declaration-files kimun.doctor kimun.graph kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los casos de vigencia del prototipo pasan como tests del producto; sobre una copia del ejemplo, deprecar la regla de QA hace que check deje de darla por rota y diga que no está vigente y por qué, y preguntado «como estaba» en una fecha anterior la vuelve a dar; declare add con un id abreviado escribe el id entero o lo rechaza.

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
