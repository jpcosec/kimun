---
sldb:
  by: agent
  at: '2026-11-30T15:16:04Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida.md
- desk/tasks/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados.md
- desk/tasks/task-nombres-canonicos-con-skos-y-namespace-por-store.md
- desk/tasks/task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador.md
- desk/tasks/task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl.md
- desk/tasks/task-retirar-kimun-legacy-el-store-viejo.md
- desk/tasks/task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle.md
- desk/tasks/task-politica-de-aportes-de-modelos-y-propuestas-persistidas.md
- desk/tasks/task-un-solo-parser-de-markdown-con-tree-sitter.md
# List of pill-xxx paths
pills: []
# List of ritual-xxx paths
rituals: []
# DAG phases: id, tasks, integration
phases: []
# e.g., system:sldb
tags: []
---

# sldb-refactor-worktree Board

## Purpose

_Explain what this board routes and why it exists._

Legacy board (`docs/v2/12 §1`: `desk/tasks/Board.md` is not editable by the CLI). It routes the
seven tasks promoted from the deskops drawer; keep it in sync by hand until the desk migrates to a
modeled artifact. The planning-era pills and rituals are in `docs/archive/desk/`.

## Notes

_Add short operational notes about the current routed set._

- External oracle for canonical-bytes [closed] - independent canonical-bytes oracle (`scripts/canon_oracle.py`, `bb oracle`).
- Rewrite the pre-v2 spec2viz specs [closed] - pre-v2 `target-*.yml` retired to `docs/archive/architecture/spec2viz/`.
- Contention test for heads commit! [active] - CAS retry and ConflictSet under concurrent writers (`kimun.kernel.heads`).
- ULID monotonicity and clock adapter [active] - time behind the Clock port in `kimun.kernel.ports`.
- Unreachable objects report and GC groundwork [active] - reshaped by the stable store (`docs/v2/12 §1` (Kernel y store, puntos 1 y 6)).
- Node host parity for the v2 kernel [active] - deferred by decision 14 (drawer/UI); `kimun.host.*` if retaken.
- Test coverage and lint tooling for Babashka [active] - lint done (`bb lint`); coverage and JVM run pending.

## Task Details

_Generated from the task references above._

- Compilador Clojure a Turtle y adaptador semantico Python de larga vida [draft] - (1) Un compilador determinista en kimun.lib.rdf.* que proyecta las proposiciones de una sesión (un valor de kimun.kernel.graph.db) a Turtle o TriG, con :how/:by como PROV, los literales tipados como XSD y cada contexto como grafo con nombre, que declara sus reglas en datos y produce los mismos bytes con la misma entrada. (2) Un proceso Python de larga vida (adapters/semantic/) que envuelve rdflib, owlrl, pySHACL y pyoxigraph, con el que kimun habla por un puerto con un contrato health/parse/serialize/isomorphic. (3) La comprobación de ida y vuelta: compilar, parsear con rdflib en el adaptador y comparar por isomorfismo de grafos.
- Compilador de vocabularios Turtle y RDF-XML a contextos Clojure y los vocabularios compilados [draft] - `kimun vocab compile <fuente> --prefix p` escribe un contexto Clojure determinista vocab.<p> en resources/kimun/vocab/<p>.clj, separando propiedades (relation con su clase :object/:datatype/:annotation/ :property) de clases e individuos (términos), con nodos anónimos como términos por huella y listas como vectores, anclado a su fuente por sha256 y comprobado de vuelta por isomorfismo contra la fuente con las pérdidas informadas; los 15 vocabularios medidos más dc, vcard y vann quedan compilados en el repo y se cargan solo cuando una declaración los requiere.
- Nombres canonicos con SKOS y namespace por store [draft] - Un contexto canónico vocab.canon con nombres sin prefijo usables directo en las declaraciones (creator, Person, Organization, title, created, label, …), cada uno unido por skos:exactMatch/closeMatch a los términos de los vocabularios compilados; cada proyecto declara su namespace; la referencia canónica kimun.kernel.base.ref entiende ns:nombre; y ns:nombre resuelve entre stores por los mismos mapeos SKOS.
- Razonamiento OWL RL y formas SHACL por el adaptador [draft] - (reason) proyecta la sesión a TriG, la razona con owlrl en el adaptador y devuelve a la sesión lo deducido como :calculated :by "owlrl <versión>", rehecho desde cero en cada corrida y sin lo que el usuario corrigió; la jerarquía por puntos es rdfs:subClassOf calculado y kimun.kernel.graph.types pierde esa convención; def-type se expande a sh:NodeShape y (validate-shapes) valida con pySHACL dando hallazgos con nombres de sh:ValidationResult; una forma solo rechaza una escritura por un hook de Acción adoptado.
- Modelo de documento como proyeccion de clase y forma SHACL [draft] - Un modelo de documento se declara como clase + sh:NodeShape + reglas de proyección; sus campos salen de sh:property; leer un documento con modelo da proposiciones :observed con las propiedades de la clase; escribirlo pasa por kimun.kernel.projection.write con un compilador determinista Clojure -> Markdown que se comprueba de vuelta; el primer caso son los modelos de tarea y de revisión de deskops con nombres estándar donde calzan.
- Retirar kimun.legacy, el store viejo [draft] - src/kimun/legacy/ y test/kimun/legacy/ dejan de existir: el registro archivo -> documento -> modelo es (isa (files …) Clase), los descriptores son clase + forma + proyección, fields set es escribir la proyección, y lo que rehace git (revisiones, planes, árbol de rutas, huellas por archivo, índices, cachés del store) se borra con sus pruebas; los grupos de la CLI y las rutas HTTP que vivían solo sobre el store se quitan o se recablean según la lista de abajo; check_rings queda sin el módulo legacy y pending-crossings solo con la entrada de kimun.kernel.base.canon.
- SPARQL por un motor existente sobre la proyeccion a Turtle [draft] - (sparql "<consulta>") responde SELECT, ASK, CONSTRUCT y DESCRIBE con pyoxigraph sobre la proyección TriG de la sesión, como operación del SDK y por las caras existentes, y la respuesta dice hasta dónde miró: momento de la proyección, contextos incluidos, tripletas y motor.
- Politica de aportes de modelos y propuestas persistidas [draft] - Un aporte de un modelo ({:r :a :b :by "<modelo> <versión>" :why :probability}) entra por una operación del SDK, una política declarada como hook de Acción decide :accept, :propose o :discard (por ejemplo por umbrales), las propuestas pendientes y todas las decisiones (aceptar, descartar, reemplazar, aceptado solo, descartado solo) se persisten en un registro versionado que sobrevive a reload! y sirve como datos de aprendizaje, y hay un puerto con un adaptador falso para System One/LLM.
- Un solo parser de Markdown con tree-sitter [draft] - Markdown se lee solo con el pod de tree-sitter (kimun.lib.markdown.cst-ast) y el parser de bloques propio se borra; el kernel deja de depender del orden del registro de lenguajes para un localizador sobre una ruta que ningún lenguaje acepta; la salida de bin/kimun declare anchors queda idéntica byte a byte.
