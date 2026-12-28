# Tarea task-un-hecho-se-indexa-al-escribirlo-kimun-trae-las-relaciones-que-faltan-y-contesta-todas-las-propiedad para executor

Agente: deskops-e-c025cf26d20a
Rama: deskops/deskops-e-c025cf26d20a
Copia de trabajo: .worktrees/deskops-e-c025cf26d20a
run_dir: runs/subagents/run-deskops-e-c025cf26d20a

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T20:30:52Z'
  authority: generated
  via: create_document
id: task-un-hecho-se-indexa-al-escribirlo-kimun-trae-las-relaciones-que-faltan-y-contesta-todas-las-propiedad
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

# Un hecho se indexa al escribirlo: kimun trae las relaciones que faltan y contesta todas las propiedades de un hecho y de un contexto

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-29, desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md): un contexto son propiedades compartidas sobre una serie de hechos, y lo ideal es que un hecho ya venga indexando sus contextos al escribirse: de qué habla, por qué canal llegó, quién y cuándo lo dijo, hasta cuándo vale. Medido en docs/v2/drafts/diseno-contexto-como-propiedades.md §1 y §2: un hecho ya trae contexto de origen, archivo y línea, cómo llegó, lector, fuente y parte; faltan de qué habla, el canal, el lenguaje de la fuente y la vigencia; ninguna proposición habla de un contexto; y aunque hoy ya se puede escribir una propiedad como proposición sobre la proposición, faltan cuatro relaciones (canal, vale mientras, pesa más que, es absoluta) y nada contesta las propiedades juntas. Es el corte 2 de ese diseño. JP contestó que «cuándo se dijo» es siempre la publicación en que kimun lo vio: la fecha escrita a mano no se guarda como «cuándo».

## Goal

_Describe the concrete result this task must produce._

kimun trae, como vocabulario propio y declarado, las relaciones para indexar un hecho que no tienen equivalente en los vocabularios que ya trae (canal, vale mientras, pesa más que, es absoluta), y la ayuda dice con cuál relación ya existente se escribe cada una de las otras (de qué habla, deprecado, vale hasta, sobreescrito por, parte de). Se escriben como proposiciones sobre la proposición o sobre el contexto, con su autor, sin cambiar ningún identificador existente. `kimun declare about --proposition ID` contesta en una respuesta todas las propiedades del hecho, separando las que trae por cómo fue dicho (contexto de origen, fuente, parte, lector, lenguaje de la fuente deducido de su tipo de archivo, y cuándo: la publicación) de las escritas sobre él, cada una con quién la escribió; `kimun declare about CONTEXTO` contesta lo dicho sobre un contexto; y una consulta contesta qué hechos comparten un conjunto de propiedades. Nada de esto se usa todavía para juzgar.

## Scope

_State what is in scope and what is out of scope._

Dentro: el vocabulario nuevo en resources/kimun/vocab o donde vivan los vocabularios propios, declare about (datos y texto), la consulta por propiedades, la ayuda (primera pantalla y help declare), docs/v2/06-superficies-y-cli.md y tests. Fuera: que la vigencia o cualquier propiedad cambie lo que check, validate-shapes u operational-value contestan (cortes 3 a 5); choques como dato; cambiar identificadores o el esquema de la base (si hiciera falta subir la versión del esquema, parar e informar); cualquier atributo de sentido o verdad.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/diseno-contexto-como-propiedades.md §0 a §3 con sus medidas (runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/, sobre todo escribir.sh y su salida, que ya escribe estas propiedades con el kimun de hoy) y las tres secciones de JP en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md. Tests primero. Reusar backing y certainty para lo que el hecho ya trae y publications para el cuándo. Las relaciones nuevas llevan etiqueta y comentario, como las de los vocabularios que kimun trae. El texto de declare about sigue la forma de las salidas en texto ya hechas (kimun.out.report). El componente command está en el tope de tamaño del lint: lo nuevo va en el componente dueño.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.support kimun.declaration-files kimun.vocabulary kimun.graph kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Sobre el ejemplo, después de escribir en un archivo de declaraciones que el hecho del README habla de la documentación y llegó por un documento leído, declare about --proposition lo contesta junto con lo que el hecho ya traía y la publicación desde la que se dice; declare about qa contesta lo dicho sobre qa; ningún identificador de las proposiciones que ya existían cambió; la ayuda de primera pantalla dice cómo indexar un hecho.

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
