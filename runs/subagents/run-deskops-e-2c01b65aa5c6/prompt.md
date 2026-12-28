# Tarea task-check-juzga-cada-regla-en-su-contexto-y-entrega-cada-choque-como-dato-pendiente-mientras-la-base-no para executor

Agente: deskops-e-2c01b65aa5c6
Rama: deskops/deskops-e-2c01b65aa5c6
Copia de trabajo: .worktrees/deskops-e-2c01b65aa5c6
run_dir: runs/subagents/run-deskops-e-2c01b65aa5c6

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T23:46:31Z'
  authority: generated
  via: create_document
id: task-check-juzga-cada-regla-en-su-contexto-y-entrega-cada-choque-como-dato-pendiente-mientras-la-base-no
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-contexto-como-propiedades.md
- docs/v2/drafts/diseno-coherencia-por-contexto.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/06-superficies-y-cli.md
- docs/v2/14-juego-del-lenguaje.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# check juzga cada regla en su contexto y entrega cada choque como dato, pendiente mientras la base no declare cómo se resuelve

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-29, desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md): hay un solo grafo que debe ser coherente; lo que choca no se rechaza, se resuelve, y un choque es la señal de que falta revisar contextos. Hoy kimun juzga una regla de QA con los hechos de todos los contextos juntos (components/shacl/src/kimun/shacl/core.cljc y adapters/semantic/kimun_semantic/ops.py, medido en docs/v2/drafts/diseno-coherencia-por-contexto.md) y por eso dice que QA rompe «un solo modo de autenticación» por lo que dice Producción; y lo informa como una violación con el mensaje del motor, no como un choque con sus hechos, sus fuentes y en qué difieren. JP contestó: una regla cuenta solo los hechos que comparten aquello de lo que la regla habla; si la ontología de la base no dice nada, el choque queda pendiente y lo que falta es que la base lo declare; y un choque pendiente sale con un código propio, distinto del de base ilegible y del de violación de una regla absoluta. Es el corte 4 de docs/v2/drafts/diseno-contexto-como-propiedades.md; es lo que destraba la pregunta 13 de docs/v2/tests/agente-nuevo/preguntas.md.

## Goal

_Describe the concrete result this task must produce._

Una regla se juzga con los hechos que valen en el contexto donde la regla se dice: los dichos ahí o en un contexto más general según skos/broader entre nombres de contextos, que estén vigentes, y que compartan las propiedades escritas de la regla (si la regla dice de qué habla con dcterms/subject, no cuenta un hecho que dice hablar de otra cosa; un hecho que no dice de qué habla sí cuenta). check NOMBRE --context C, check sin nombre (parte «rules»), validate-shapes y operational-value juzgan así. Cuando lo que queda rompe la regla, la respuesta trae el choque como dato (§5 del diseño): contexto, término, regla y dónde se dice y de qué habla, el límite que se pasó, cada hecho con su id, lo que dice y todas sus propiedades (las que trae y las escritas, con fuente, quién y desde qué publicación), en qué propiedades difieren, el estado y las salidas: qué se puede escribir para resolverlo, cada una con su comando. En este corte el estado es siempre pendiente y dice que la base todavía no declaró cómo se resuelve. Un choque pendiente sale con el código 4 (conflict), tipo de error propio; el 3 queda para la base que no se puede leer. La ayuda deja de decir que se juzga con los hechos de todos los contextos.

## Scope

_State what is in scope and what is out of scope._

Dentro: qué hechos entran al juzgar (components/shacl y lo que le arma los grafos al adaptador), el choque como dato y su texto, el código 4 y su tipo de error en la tabla de errores, check con y sin nombre, validate-shapes, operational-value, la ayuda, docs/v2/06-superficies-y-cli.md, los fixtures y tests. Fuera: leer kimun/absolute y kimun/outweighs y los estados «violación» y «resuelto por» (corte 5; aquí todo choque es pendiente); reglas que comparan dos contextos entre sí; guardar el choque (se recalcula); el esquema de la base; cualquier atributo de sentido o verdad; las reglas de def-type si no son proposiciones (decir en el informe cómo quedan).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-contexto-como-propiedades.md §0, §4.2 (pasos 1 a 4 y 7), §4.3 ejemplo 1, §5 y §6.2; docs/v2/drafts/diseno-coherencia-por-contexto.md para dónde se mezclan hoy los contextos; las secciones de JP en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md; y el prototipo runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/metodologia.clj: sus casos 1a, 1b y 1g pasan a tests del producto. Tests primero, con el ejemplo de docs/v2/tests/agente-nuevo/proyecto en sus tres publicaciones como caso de punta a punta: en la segunda, un choque pendiente dentro de QA con los dos hechos (README y config) y en qué difieren; en la tercera, QA coherente aunque Producción diga OAuth. Reusar kimun.proposition.properties para las propiedades de cada hecho y kimun.proposition.validity para sacar lo no vigente. Una corrida del motor por contexto donde se dice alguna regla; medir el costo sobre este repo y decirlo. El componente command está cerca del tope de tamaño del lint: lo nuevo va en el componente dueño.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.shacl kimun.proposition kimun.declaration-files kimun.doctor kimun.graph kimun.errors kimun.service kimun.http
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Sobre el ejemplo: en la tercera publicación check api-de-pagos --context qa sale con 0 y dice que QA es coherente; en la segunda sale con 4 y entrega un choque con los dos hechos, sus fuentes, en qué difieren y las salidas con sus comandos; check sin nombre contesta lo mismo en su parte de reglas. Los casos 1a, 1b y 1g del prototipo pasan como tests del producto. Sobre este repo, el informe dice qué hallazgos de reglas cambiaron y por qué.

## Contexto

References:
- docs/v2/drafts/diseno-contexto-como-propiedades.md
- docs/v2/drafts/diseno-coherencia-por-contexto.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/06-superficies-y-cli.md
- docs/v2/14-juego-del-lenguaje.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
