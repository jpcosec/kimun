FILE:desk/tasks/task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle.md
---
sldb:
  by: agent
  at: '2026-11-30T15:14:45Z'
  authority: generated
  via: create_document
id: task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# SPARQL por un motor existente sobre la proyeccion a Turtle

## Rationale

_Explain why this task exists or the business driver behind it._

Respuesta del dueño 7 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): SPARQL lo responde un motor existente (Oxigraph o rdflib) sobre la proyección a Turtle; no hay traductor propio (esto reemplaza §5.7 del diseño, que proponía traducir SPARQL a Datalog). Principio 8 de docs/v2/principios.md: toda respuesta dice hasta dónde miró.

## Goal

_Describe the concrete result this task must produce._

(sparql "<consulta>") responde SELECT, ASK, CONSTRUCT y DESCRIBE con pyoxigraph sobre la proyección TriG de la sesión, como operación del SDK y por las caras existentes, y la respuesta dice hasta dónde miró: momento de la proyección, contextos incluidos, tripletas y motor.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Adaptador kimun_semantic, operación nueva sparql {"data": {"text", "format": "trig"}, "query": s} -> {"engine": "pyoxigraph <versión>", "form": "select"|"ask"|"construct"|"describe", "vars": [...], "rows": [{var: T}], "boolean": bool, "triples": "<N-Quads ordenadas>"} con T = {"iri"} | {"bnode"} | {"literal", "datatype", "lang"}; carga el TriG en un pyoxigraph.Store en memoria, con el grafo por defecto como unión de los grafos con nombre (use_default_graph_as_union=True), y corre la consulta; una consulta de actualización (INSERT, DELETE, LOAD, CLEAR, CREATE, DROP…) -> error "read-only"; error de sintaxis -> "query-error" con mensaje. El adaptador conserva el Store de la última proyección mientras el sha256 del texto no cambie, para no recargarlo en cada consulta. (B) kimun.lib.rdf.sparql: (sparql q) | (sparql q {:contexts #{...} :limit n}) proyecta la sesión con kimun.lib.rdf.turtle (:trig, solo los contextos pedidos, todos por defecto), llama sparql y mapea los valores: IRI -> la referencia de kimun por kimun.lib.rdf.iri/iri->ref cuando vuelve, si no {:iri "<IRI>"}; literal -> el literal de kimun (escalar o mapa {:literal :datatype}/{:literal :lang}); nodo anónimo -> {:bnode id}. Respuesta: {:form :vars :rows | :boolean | :triples, :looked {:projected-at "<instante ISO-8601 UTC de la proyección>" :contexts [contextos incluidos, ordenados] :triples <tripletas proyectadas> :engine "pyoxigraph <versión>" :lost <conteo de :lost de la proyección>}}. :limit (por defecto 1000) corta :rows y la respuesta trae :truncated true cuando cortó. Errores: :sparql/read-only, :sparql/query-error (con :message), los :semantic/* del puerto. (C) Caras: entrada en sdk-catalog-entries de kimun.ops.sdk (read-only true), con lo que eval, repl, mcp y la ruta HTTP de eval ya la exponen; CLI nueva `kimun sparql QUERY | -f FILE [--context C …] [--limit N]` en kimun.face.cli.commands.sparql, registrada en kimun.face.cli.main con su línea de ayuda; salida JSON con el mismo mapa. (D) Docs: nota fechada en el diseño §5.7 (la decisión del dueño reemplaza la traducción a Datalog). FUERA: traductor SPARQL -> Datalog, actualizar el grafo por SPARQL, endpoint SPARQL por HTTP con el protocolo SPARQL 1.1, razonar antes de consultar (si el usuario corrió (reason), lo calculado ya está en la sesión y entra en la proyección).

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-sparql, rama feat/sparql, desde main con la tarea del compilador Turtle ya integrada. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Orden: (1) operación sparql del adaptador con pytest (las cuatro formas, actualización rechazada, error de sintaxis, caché por sha256); (2) kimun.lib.rdf.sparql con pruebas sobre una sesión fija (test/kimun/lib/rdf/sparql_test.cljc: SELECT por relación, ASK, CONSTRUCT, filtro por literal tipado e idioma, :contexts restringe, :looked completo, :truncated); (3) CLI y catálogo. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md). Evidencia en runs/subagents/2026-11-30-task-sparql/: tres consultas sobre este repo con su respuesta completa y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun sparql 'SELECT ?a ?b WHERE { ?a ?r ?b } LIMIT 5' responde con :looked

## Done When

_Name the observable condition that makes the task complete._

(sparql …) y `kimun sparql` responden las cuatro formas con pyoxigraph sobre la proyección TriG, rechazan actualizaciones y dicen hasta dónde miraron; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-sparql/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

