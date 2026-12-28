# Tarea task-la-ayuda-de-kimun-se-lee-por-tarea-cada-grupo-explica-lo-suyo-y-lo-que-hoy-solo-esta-en-el-catalogo para executor

Agente: deskops-e-a397306fbf8f
Rama: deskops/deskops-e-a397306fbf8f
Copia de trabajo: .worktrees/deskops-e-a397306fbf8f
run_dir: runs/subagents/run-deskops-e-a397306fbf8f

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T08:03:26Z'
  authority: generated
  via: create_document
id: task-la-ayuda-de-kimun-se-lee-por-tarea-cada-grupo-explica-lo-suyo-y-lo-que-hoy-solo-esta-en-el-catalogo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-linea-base.md
- runs/agente-nuevo/2026-12-28-segunda-corrida.md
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

# La ayuda de kimun se lee por tarea: cada grupo explica lo suyo y lo que hoy solo está en el catálogo de eval se encuentra desde --help

## Rationale

_Explain why this task exists or the business driver behind it._

Dos agentes sin contexto (runs/agente-nuevo/2026-12-28-linea-base.md, runs/agente-nuevo/2026-12-28-segunda-corrida.md) dijeron lo mismo: la ayuda es una pantalla de unas 110 líneas sin jerarquía, `kimun <grupo> --help` repite la misma línea, y lo que resuelve casi todo (validate-shapes, export-rdf, certainty, anchors, q) solo aparece en `eval '(sdk-catalog)'`, 89 formas en una línea, que la ayuda apenas nombra. Es el nodo Z5 del plan.

## Goal

_Describe the concrete result this task must produce._

Un recién llegado encuentra desde `kimun --help` cómo hacer cada tarea de la prueba: qué dice una fuente, qué decía antes y qué cambió, por qué se sostiene un hecho, comprobar las reglas, exportar y consultar en lenguajes estándar; y `kimun <grupo> --help` da la ayuda propia de ese grupo con un ejemplo que corre.

## Scope

_State what is in scope and what is out of scope._

Dentro: el texto y la estructura de la ayuda (components/surface, components/command, bases/cli), la presentación de (sdk-catalog) y (help) en eval, docs/v2/06-superficies-y-cli.md y sus tests y fixtures. Fuera: agregar comandos o capacidades nuevas (probar un cambio sin escribirlo, validar por contexto o en una publicación, la batería de lenguajes: son otros nodos; la ayuda no debe prometer lo que no existe), y cambiar el comportamiento de ningún comando, salvo los dos defectos de salida listados.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-linea-base.md y runs/agente-nuevo/2026-12-28-segunda-corrida.md (secciones «dónde se perdió» y «qué me costó»), docs/v2/tests/agente-nuevo/preguntas.md y cómo se arma hoy la ayuda (kimun --help, help <grupo>, <grupo> --help, eval '(help)', eval '(sdk-catalog)'). Rediseñar: la primera pantalla corta, ordenada por lo que se quiere hacer, con una línea por tarea que nombra el comando o la forma de eval que la resuelve y cómo pedir más; ayuda propia por grupo con sus subcomandos, opciones y un ejemplo; el catálogo del SDK legible (una forma por línea, agrupado por categoría, con su descripción) y filtrable por categoría o palabra; las formas del SDK que contestan tareas comunes (validate-shapes, certainty, anchors, export-rdf, q) nombradas desde la ayuda de primer nivel. Cada ejemplo de la ayuda tiene un test que lo corre, como ya hace asking_test con sparql. Arreglar de paso, con test: `vocab check` falla con salida 0, y un grupo desconocido contesta JSON aunque se pida --format text. Medir antes y después: líneas de la primera pantalla y, para cada pregunta 1, 2, 9, 10, 14 y 15, cuántos pasos de ayuda hacen falta para llegar al comando.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.session kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los tests pasan, incluidos los que corren cada ejemplo de la ayuda; la primera pantalla nombra cada tarea listada; `kimun <grupo> --help` es distinto por grupo; el catálogo se lee y se filtra; los dos defectos de salida están arreglados.

## Contexto

References:
- runs/agente-nuevo/2026-12-28-linea-base.md
- runs/agente-nuevo/2026-12-28-segunda-corrida.md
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
