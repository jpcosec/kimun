# Tarea task-lo-que-kimun-dice-de-si-mismo-y-de-un-respaldo-es-cierto-o-escribe-una-violacion-sale-con-su-codigo para executor

Agente: deskops-e-bbbf7a95c657
Rama: deskops/deskops-e-bbbf7a95c657
Copia de trabajo: .worktrees/deskops-e-bbbf7a95c657
run_dir: runs/subagents/run-deskops-e-bbbf7a95c657

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T10:18:54Z'
  authority: generated
  via: create_document
id: task-lo-que-kimun-dice-de-si-mismo-y-de-un-respaldo-es-cierto-o-escribe-una-violacion-sale-con-su-codigo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-tercera-corrida.md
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

# Lo que kimun dice de sí mismo y de un respaldo es cierto: -o escribe, una violación sale con su código, y el respaldo trae su texto, sus líneas y desde qué publicación vale

## Rationale

_Explain why this task exists or the business driver behind it._

En la tercera corrida del agente nuevo (runs/agente-nuevo/2026-12-28-tercera-corrida.md, «falso o engañoso») el agente listó cosas que kimun dice y no cumple, o que obligan a cruzar tres comandos: -o FILE con eval no escribe ni avisa; validate-shapes, check y operational-value salen con 0 aunque reporten violación; certainty de una proposición que ya no existe da nil; about --proposition y certainty no dicen desde qué publicación vale cada respaldo; declare about --path no muestra el texto citado ni las líneas; sparql informa :lost N sin decir qué; propagation-plan suena a contrafactual y no lo es.

## Goal

_Describe the concrete result this task must produce._

Cada uno de esos siete puntos queda arreglado o dicho con verdad en la ayuda: -o FILE escribe con eval o falla diciéndolo; una comprobación de reglas que reporta violación sale con el mismo código que doctor (3) o la ayuda dice por qué no; certainty distingue «nunca existió» de «dejó de sostenerse» y dice en qué publicación dejó de hacerlo; el respaldo de un hecho trae, en una sola respuesta, archivo, parte, líneas, texto citado y la publicación desde la que vale; sparql dice qué perdió o cómo verlo; la descripción de propagation-plan dice que mira ediciones ya hechas.

## Scope

_State what is in scope and what is out of scope._

Dentro: los comandos y formas nombrados (eval -o, check, validate-shapes, operational-value, certainty, declare about, sparql, propagation-plan), su ayuda y docs/v2/06-superficies-y-cli.md, y tests. Fuera: cambiar qué hechos ve una regla (decisión de JP, D9: la respuesta de check y operational-value sigue mezclando contextos, y la ayuda lo sigue diciendo); probar un cambio sin escribirlo; validar en una publicación pasada; cualquier atributo de sentido o verdad. Si cambiar el código de salida de validate-shapes, check u operational-value rompe consumidores (hooks, guardas, MCP, HTTP), no se cambia: se deja dicho en la ayuda y en el informe.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-tercera-corrida.md y las otras dos corridas en runs/agente-nuevo/, docs/v2/tests/agente-nuevo/preguntas.md (10, 11, 12) y el código de cada comando. Reproducir primero cada punto sobre el ejemplo armado con docs/v2/tests/agente-nuevo/armar.sh y anotar comando y salida; lo que no se reproduzca, decirlo y no tocarlo. Tests primero. Para el respaldo con su publicación usar lo que ya existe en graph-store (publications, publication-diff, database/touched): la primera publicación en que la proposición tiene esa fuente, sin guardar nada nuevo en la base. El texto citado y las líneas ya los calculan declare anchors y el export RDF (oa:exact, line=): reusar eso. Actualizar help_test si cambia un ejemplo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.session kimun.support kimun.anchoring kimun.graph-store kimun.errors kimun.service kimun.shacl
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Cada punto tiene su test y su comando con salida antes y después en el informe, o la nota de que no se reprodujo; sobre el ejemplo, una sola respuesta de kimun contesta la pregunta 10 entera (archivo, parte, líneas, texto y publicación de cada respaldo).

## Contexto

References:
- runs/agente-nuevo/2026-12-28-tercera-corrida.md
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
