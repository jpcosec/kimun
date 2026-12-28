# Tarea task-disenar-el-contexto-como-propiedades-compartidas-la-metodologia-para-resolver-choques-y-el-reemplazo para executor

Agente: deskops-e-220921d4fbfd
Rama: deskops/deskops-e-220921d4fbfd
Copia de trabajo: .worktrees/deskops-e-220921d4fbfd
run_dir: runs/subagents/run-deskops-e-220921d4fbfd

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T18:12:17Z'
  authority: generated
  via: create_document
id: task-disenar-el-contexto-como-propiedades-compartidas-la-metodologia-para-resolver-choques-y-el-reemplazo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-coherencia-por-contexto.md
- docs/v2/00-nucleo.md
- docs/v2/14-juego-del-lenguaje.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Diseñar el contexto como propiedades compartidas, la metodología para resolver choques y el reemplazo de doctor

## Rationale

_Explain why this task exists or the business driver behind it._

JP precisó el modelo el 2026-12-29 (desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, «Segunda precisión de JP sobre el contexto»): un contexto son propiedades compartidas sobre una serie de hechos (de qué se habla y también cómo se dice: canal, lenguaje, ontología); un hecho indexa sus contextos al escribirse; la fecha indexa contextos; todo hecho parte con el mismo nivel de validez y cada ontología declara las jerarquías que resuelven sus choques, con una metodología en vez de reglas universales; lo general vale en lo fino salvo excepción, pero hay reglas absolutas; y doctor está mal planteado, porque mezcla diagnosticar la instalación con diagnosticar la base de conocimiento. El borrador docs/v2/drafts/diseno-coherencia-por-contexto.md acertó el fondo y quedó corto en esto: trata el contexto como un nombre en una taxonomía de un solo eje y propone una regla fija de kimun para lo general y lo fino.

## Goal

_Describe the concrete result this task must produce._

Un borrador en docs/v2/drafts/ que convierte esas precisiones en una propuesta concreta y medida, lista para cortar en tareas de código: (1) el modelo en una página, con el ejemplo; (2) cómo se escribe hoy un hecho y qué índices de contexto ya trae sin que nadie los pida (archivo, parte, lector, quién, cuándo, publicación, lenguaje de la fuente) y cuáles faltan, medido sobre el ejemplo y este repo; (3) la forma de datos: un contexto como conjunto de propiedades del que se predica, un hecho que indexa varios, la vigencia (deprecado, válido hasta, sobreescrito por, válido mientras) como índice, guardado sin cambiar identificadores existentes; (4) la metodología: cómo una base declara en su ontología qué pesa más al resolver un choque y si una regla es absoluta o admite excepciones en lo fino, con dos o tres ejemplos resueltos (el de la API de pagos, el de «no dejamos cosas hardcodeadas», y una regla deprecada por fecha), y qué pasa cuando la ontología no dice nada; (5) qué es un choque como dato: hechos, contextos de cada uno, fuentes, quién y cuándo, la regla o la incompatibilidad, y las salidas (revisar contextos, corregir, deprecar, declarar precedencia); (6) doctor replanteado: qué comprueba hoy (cada check-* de components/doctor), cuáles son de la instalación y cuáles de la base de conocimiento, y la propuesta de comandos, salidas y códigos para cada mitad; (7) el orden de cortes de código, cada uno con lo que un agente sin contexto podría hacer al terminar.

## Scope

_State what is in scope and what is out of scope._

Dentro: el borrador, scripts de medición y salidas en runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/, y una nota en docs/v2/drafts/diseno-coherencia-por-contexto.md que remita al nuevo donde lo reemplaza. Fuera: tocar código del producto; la capa G (J1 sigue abierta: nada de verdadero o falso; se habla de dicho, respaldado, vigente, en choque); un sistema de reglas universal o un catálogo de choques posibles (JP lo descartó: se propone una metodología y cómo probarla).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer enteras las dos secciones de JP en desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md («Corrección…» y «Segunda precisión…»), docs/v2/drafts/diseno-coherencia-por-contexto.md, docs/v2/00-nucleo.md, docs/v2/14-juego-del-lenguaje.md y runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md desde CRAB. Medir antes de proponer: qué trae hoy cada proposición y cada anclaje (campos, lector, :how, :by, :at, fuentes, publicación) sobre el ejemplo de docs/v2/tests/agente-nuevo/ y sobre este repo. Para doctor, leer components/doctor/src/kimun/doctor/doctor.cljc y correrlo sobre el ejemplo y sobre un directorio sin proyecto. Las decisiones de guardado son del diseño, no de JP: elegir y justificar con el costo medido. Lo que siga siendo de JP se lista corto, con opciones y recomendación; no más de cinco.

## Validation

_List the checks required before this task can close._

- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador abre con el modelo en una página que JP puede corregir en dos minutos, resuelve los tres ejemplos con la metodología, clasifica cada comprobación de doctor y termina con el orden de cortes.

## Contexto

References:
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/drafts/diseno-coherencia-por-contexto.md
- docs/v2/00-nucleo.md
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
