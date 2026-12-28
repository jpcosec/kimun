# Tarea task-kimun-corre-una-bateria-de-lenguajes-formales-y-dice-por-lenguaje-y-nivel-que-pasa-y-que-falta para executor

Agente: deskops-e-65280d4f5a76
Rama: deskops/deskops-e-65280d4f5a76
Copia de trabajo: .worktrees/deskops-e-65280d4f5a76
run_dir: runs/subagents/run-deskops-e-65280d4f5a76

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T09:06:46Z'
  authority: generated
  via: create_document
id: task-kimun-corre-una-bateria-de-lenguajes-formales-y-dice-por-lenguaje-y-nivel-que-pasa-y-que-falta
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/bateria-lenguajes-formales.md
- runs/agente-nuevo/2026-12-28-segunda-corrida.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/17-estandares.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# kimun corre una batería de lenguajes formales y dice, por lenguaje y nivel, qué pasa y qué falta

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-28): los lenguajes formales (RDF, SKOS, SPARQL, SHACL, OWL, SCXML, Prolog, ELIZA, Lisp, SHRDLU) son pruebas de lo que el grafo puede expresar y ejecutar. El borrador docs/v2/drafts/bateria-lenguajes-formales.md define la batería, pero no hay nada que la corra: en la prueba del agente nuevo (runs/agente-nuevo/2026-12-28-segunda-corrida.md, pregunta 16) el agente probó siete nombres de comando y terminó corriendo cada adaptador a mano. Es el nodo L2 del plan, primer corte.

## Goal

_Describe the concrete result this task must produce._

Un comando de kimun corre la batería y contesta una tabla: por formalismo y por nivel (representa, conserva el significado, ejecuta igual), el resultado (passed, failed, cantTell, inapplicable, untested) con su razón. En este corte corren de verdad RDF y SKOS en los niveles 1 y 2, y SPARQL en el nivel 3 sobre la parte que Datalog ya admite; los demás formalismos salen como untested con la razón y el nodo del plan que les falta. Mandar el caso al oráculo y devolver su respuesta no cuenta como ejecutar: sale como delegado.

## Scope

_State what is in scope and what is out of scope._

Dentro: los casos mínimos de RDF, SKOS y SPARQL con su oráculo (rdflib, owlrl, pyoxigraph, ya en adapters/semantic), el comando y su forma en el SDK, su entrada en la ayuda (sacándolo de la sección «not yet») y en docs/v2/06-superficies-y-cli.md, y tests. Los casos viven en este repo (la decisión de JP sobre dónde viven queda abierta: dejarlos en un solo directorio, fácil de mover). Fuera: implementar SHACL u OWL en el motor, instalar oráculos nuevos (SCXML, Prolog, ELIZA), los casos de los otros siete formalismos, y registrar los resultados en la base (cruza con la capa G).

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer docs/v2/drafts/bateria-lenguajes-formales.md entero (sobre todo §2, §3, §4.1 a §4.3, §5 y §7) y runs/agente-nuevo/2026-12-28-segunda-corrida.md. Ver qué existe: components/rdf, vocabulary (compiler y :lost), sparql, graph-query (reglas Datalog), export-rdf y export-rdf-check, adapters/semantic. Tests primero, por caso y nivel, con un control negativo por nivel (un caso que debe fallar y falla). RDF nivel 1: el caso mínimo de §4.1 queda escrito como proposiciones con :lost vacío; nivel 2: ida y vuelta isomorfa según rdflib. SKOS niveles 1 y 2 igual, con su caso de §4.2. SPARQL nivel 3: las consultas del caso de §4.3 que Datalog admite dan las mismas filas en graph-query y en pyoxigraph; las que no admite salen failed o untested con la operación que falta nombrada. Los siete formalismos restantes: una fila cada uno, untested, con la razón tomada de docs/v2/drafts/bateria-lenguajes-formales.md §3 y §5. La salida en texto es una tabla que se lee sin conocer kimun; cada resultado distinto de passed dice qué falta. El comando no necesita un proyecto con vocabularios propios: trae sus casos.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.rdf kimun.sparql kimun.vocabulary kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Los tests pasan con sus controles negativos; el comando corre sobre un proyecto cualquiera y contesta la tabla de los diez formalismos; la ayuda de primer nivel lo nombra y ya no lo lista como «not yet»; ninguna fila dice passed sin que el caso haya corrido contra su oráculo.

## Contexto

References:
- docs/v2/drafts/bateria-lenguajes-formales.md
- runs/agente-nuevo/2026-12-28-segunda-corrida.md
- desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md
- docs/v2/17-estandares.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
