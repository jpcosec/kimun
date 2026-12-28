# Tarea task-kimun-contesta-que-dejaria-de-tener-respaldo-si-una-fuente-callara-y-sus-respuestas-en-texto-se-leen para executor

Agente: deskops-e-aa01b3ca528b
Rama: deskops/deskops-e-aa01b3ca528b
Copia de trabajo: .worktrees/deskops-e-aa01b3ca528b
run_dir: runs/subagents/run-deskops-e-aa01b3ca528b

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T11:53:26Z'
  authority: generated
  via: create_document
id: task-kimun-contesta-que-dejaria-de-tener-respaldo-si-una-fuente-callara-y-sus-respuestas-en-texto-se-leen
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-cuarta-corrida.md
- docs/v2/tests/agente-nuevo/preguntas.md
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

# kimun contesta qué dejaría de tener respaldo si una fuente callara, y sus respuestas en texto se leen

## Rationale

_Explain why this task exists or the business driver behind it._

Cuarta corrida del agente nuevo (runs/agente-nuevo/2026-12-28-cuarta-corrida.md): la pregunta 11 («si el README dejara de decirlo, ¿seguiría sostenido?») sigue siendo inferencia del agente, porque no hay forma que la conteste; y el agente marcó como difícil de leer casi toda la salida en texto (mapas EDN en una línea), la tabla de languages recortada con «…» y con rutas internas, el backing vacío de una proposición que ya no se dice, dos convenciones de líneas y que sacar un export a un archivo exige un script.

## Goal

_Describe the concrete result this task must produce._

Una forma y un comando de solo lectura contestan, para una fuente (archivo, o archivo y parte), qué hechos dejarían de tener respaldo si esa fuente dejara de decirlos y cuáles seguirían sostenidos y por qué otro respaldo, sin escribir nada. Es una cuenta sobre los respaldos que kimun ya conoce, no una prueba de un cambio ni un juicio de reglas, y la ayuda lo dice así. Además: declare about, publications show y publications diff tienen una salida en texto que se lee (una fila por afirmación o por respaldo, ids abreviados); languages no recorta su explicación ni cita rutas o nodos que un usuario no puede consultar; una proposición que ya no se dice muestra en qué parte y líneas se apoyaba en la última publicación en que se dijo; el export RDF se puede dejar en un archivo con un comando; las líneas se cuentan igual en todas las respuestas o cada una dice cómo cuenta.

## Scope

_State what is in scope and what is out of scope._

Dentro: la forma y el comando nuevos, las salidas en texto nombradas, languages, backing de lo que ya no se dice, el export a archivo, la convención de líneas, :declared-at en publications (que no liste un lector cuya fuente se perdió), la ayuda (la línea «not yet» correspondiente y la portada), docs/v2/06-superficies-y-cli.md y tests. Fuera: qué hechos ve una regla de un contexto (decisión de JP, D9), probar una afirmación sin escribirla, validar en una publicación pasada, cualquier atributo de sentido o verdad, y cambiar la forma de los datos en --format json o edn (solo se agrega; los consumidores no se rompen).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-cuarta-corrida.md y las corridas anteriores en runs/agente-nuevo/, docs/v2/tests/agente-nuevo/preguntas.md (11), y el código de support/backing, certainty, publications y language-battery. Reproducir cada punto sobre el ejemplo armado con docs/v2/tests/agente-nuevo/armar.sh; lo que no se reproduzca se informa y no se toca. Tests primero. El contrafactual reusa backing: quita los respaldos que vienen de la fuente dada y recalcula certainty en memoria; contesta por hecho «seguiría sostenido por X» o «quedaría sin respaldo». Agregarlo a help_test con su ejemplo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.session kimun.support kimun.graph-store kimun.language-battery kimun.out kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Sobre el ejemplo, un comando de kimun contesta la pregunta 11 (SAML en QA seguiría sostenido por config/qa.yaml si el README callara) sin tocar el proyecto; cada punto tiene su test y su salida antes y después en el informe, o la nota de que no se reprodujo.

## Contexto

References:
- runs/agente-nuevo/2026-12-28-cuarta-corrida.md
- docs/v2/tests/agente-nuevo/preguntas.md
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
