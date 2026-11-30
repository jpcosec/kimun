FILE:desk/tasks/task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida.md
---
sldb:
  by: agent
  at: '2026-11-30T16:25:04Z'
  authority: generated
  via: save_document_payload
id: task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Compilador Clojure a Turtle y adaptador semantico Python de larga vida

## Rationale

_Explain why this task exists or the business driver behind it._

El dueño respondió el 2026-12-01 las decisiones 3, 5, 6 y 7 del modelo semántico con sus principios (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): no se reimplementa lo que ya existe (rdflib, owlrl, pySHACL, Oxigraph se usan por adaptador; aprobó la dependencia de Python en el camino central con un adaptador de larga vida) y Clojure se compila de forma determinista a Turtle para los motores (dice sus reglas, mismos bytes con la misma entrada, comprueba de vuelta). Esta tarea pone las dos piezas de las que dependen las demás (vocabularios, razonamiento, SHACL, SPARQL): el compilador y el proceso Python. Diseño: docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §3 (tabla de expansión a nombres estándar) y §4.

## Goal

_Describe the concrete result this task must produce._

(1) Un compilador determinista en kimun.lib.rdf.* que proyecta las proposiciones de una sesión (un valor de kimun.kernel.graph.db) a Turtle o TriG, con :how/:by como PROV, los literales tipados como XSD y cada contexto como grafo con nombre, que declara sus reglas en datos y produce los mismos bytes con la misma entrada. (2) Un proceso Python de larga vida (adapters/semantic/) que envuelve rdflib, owlrl, pySHACL y pyoxigraph, con el que kimun habla por un puerto con un contrato health/parse/serialize/isomorphic. (3) La comprobación de ida y vuelta: compilar, parsear con rdflib en el adaptador y comparar por isomorfismo de grafos.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Librería nueva kimun.lib.rdf: agregar "rdf" a `libs` y "kimun.lib.rdf." #{"clojure." "babashka." "cheshire."} a `external-libs` en scripts/check_rings.clj; sin cruces nuevos en `pending-crossings` (sigue solo la entrada documentada de kimun.kernel.base.canon). (B) kimun.lib.rdf.iri: reglas de IRI, todas puras y con inversa `iri->ref` (la necesita la tarea de SPARQL): término de un contexto cuyo ns tiene metadata {:iri I} -> I + nombre local; término sin IRI de contexto -> urn:kimun:term:<nombre del término codificado por porcentaje RFC 3986 unreserved>; cualquier otra referencia canónica (at:, files:, doc:, generated:, view:) -> urn:kimun:ref:<kimun.kernel.base.ref/render codificado por porcentaje>; proposición -> urn:kimun:prop:<id>; autor (:by) -> urn:kimun:agent:<:by codificado>; contexto -> urn:kimun:context:<nombre del contexto>; vocabulario propio de kimun -> prefijo kimun: = urn:kimun:vocab: (how, declared, observed, proposed, calculated, keyword). Un literal: string -> "s" (xsd:string implícito); entero -> xsd:integer; double -> xsd:double; booleano -> xsd:boolean; keyword -> "nombre"^^kimun:keyword; mapa de literal tipado {:literal :datatype "xsd:T"} -> "lex"^^xsd:T; texto con idioma {:literal :lang} -> "t"@lang. (C) kimun.lib.rdf.turtle: `(compile-db db opts)` con opts {:format :turtle|:trig :contexts #{...}|nil} -> {:format :text :triples n :rules rules :lost [...]}; `rules` es un def público, una tabla de datos [{:from <forma kimun> :to <tripletas> :reversible bool}] que cubre: proposición (R A B) -> tripleta <A> <R> <B> en el grafo con nombre de su contexto; (relation r doc) -> r rdf:type rdf:Property y rdfs:comment; type-of -> rdf:type; procedencia de cada proposición por reificación: urn:kimun:prop:<id> a rdf:Statement con rdf:subject/rdf:predicate/rdf:object, kimun:how kimun:<how>, prov:wasAttributedTo <agente> (si :by no es nil, y el agente con rdfs:label "<:by>"), prov:wasRevisionOf urn:kimun:prop:<id reemplazado> para :replaces; :observed agrega prov:wasGeneratedBy urn:kimun:activity:reading. Las reificaciones van en el grafo con nombre urn:kimun:context:kimun.provenance. Una proposición que es A o B de otra se nombra urn:kimun:prop:<id>. Con :turtle y más de un contexto, la salida es la unión sin grafos (la procedencia se conserva por reificación) y :lost dice que se perdió la separación por contexto; con :trig cada contexto es su bloque GRAPH. Lo que no tenga regla se informa en :lost como {:what :id :reason}, nunca se descarta en silencio. Determinismo: @prefix ordenados por prefijo; grafos ordenados por IRI; sujetos ordenados por su forma N-Triples; predicados y objetos también; escapes según Turtle 1.1 §6.4; fin de línea \n; sin fecha ni versión variable en la salida. `(compile-nquads db opts)` produce las mismas tripletas como N-Quads, una por línea y ordenadas: es la referencia simple contra la que se compara el Turtle. (D) Adaptador Python en adapters/semantic/: paquete kimun_semantic (`python -m kimun_semantic` lee peticiones JSON de una línea por stdin y responde una línea JSON por stdout, en orden; stderr solo para logs). Petición {"id": n, "op": s, "args": {...}}; respuesta {"id": n, "ok": true, "result": {...}} o {"id": n, "ok": false, "error": {"type": s, "message": s, "line": n|null}}. Operaciones de esta tarea: health -> {"python", "rdflib", "owlrl", "pyshacl", "pyoxigraph" (versiones), "pid"}; parse {"text", "format": "turtle"|"trig"|"nquads"|"nt"|"xml"} -> {"triples": n, "graphs": [IRIs ordenados]}; serialize {"text", "from", "to"} -> {"text"}; isomorphic {"a": {"text", "format"}, "b": {...}} -> {"isomorphic": bool, "only_a": [hasta 50 líneas N-Quads], "only_b": [...]} con rdflib.compare.isomorphic grafo por grafo y graph_diff para las diferencias. Tipos de error: "parse-error", "bad-request", "unknown-op". requirements.txt con versiones exactas (rdflib==7.6.0, que es la que midió runs/research/2026-11-30-vocabularios/; owlrl, pyshacl y pyoxigraph en las versiones que resuelva uv el día de la ejecución, compatibles con rdflib 7.6.0 y con Python 3.12 y 3.13). Entorno: `uv venv adapters/semantic/.venv` y `uv pip install --python adapters/semantic/.venv/bin/python -r adapters/semantic/requirements.txt`, expuesto como tarea `bb semantic-env`; .venv queda ignorado por git. Pruebas pytest en adapters/semantic/tests/. (E) Puerto en Clojure: kimun.lib.rdf.engine define el protocolo SemanticEngine (health, parse, serialize, isomorphic, close) y kimun.lib.rdf.process lo implementa: arranca el proceso con babashka.process la primera vez que se usa y lo reutiliza en todo el proceso bb (estado en un delay/atom de la librería; la regla de no-def-mutable es solo del kernel), lo cierra con un shutdown hook. Intérprete: env KIMUN_SEMANTIC_PYTHON, si no <raíz del repo>/adapters/semantic/.venv/bin/python; si no existe, error :semantic/unavailable con la ruta buscada y el comando que lo crea. Cada petición tiene timeout (60 s por defecto, opción :timeout-ms) -> :semantic/timeout; proceso muerto -> :semantic/process-died y la siguiente llamada lo rearranca una vez; error del lado Python -> :semantic/<type> (:semantic/parse-error, :semantic/bad-request, :semantic/unknown-op) con :message y :line. Errores con kimun.kernel.base.err/raise. (F) SDK (kimun.ops.sdk, con su entrada en sdk-catalog-entries): (export-rdf) | (export-rdf {:format :trig :contexts [...]}) solo lectura -> {:format :text :triples :lost}; (export-rdf-check) | (export-rdf-check opts) -> {:isomorphic :triples :only-turtle :only-reference :lost}, que compila Turtle/TriG y N-Quads, los manda a isomorphic y devuelve el resultado; (semantic-health) -> la respuesta de health. (G) CI: .github/workflows/ci.yml instala uv y corre `bb semantic-env` antes de `bb test`. (H) Docs: nota fechada en docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §3 (el compilador existe, dónde están sus reglas) y en docs/v2/03-estandares-de-codigo.md si cambian los anillos. FUERA: leer vocabularios y compilar Turtle a Clojure (tarea de vocabularios), razonar, SHACL, SPARQL, nombres canónicos y namespace por store, cualquier cambio a canon o a los ids.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree: el que crea `deskops dispatch start executor` desde main, con su rama . Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter $HOME/bin/memcap 3 bb …`; en el worktree además KIMUN_SEMANTIC_PYTHON=<checkout principal>/adapters/semantic/.venv/bin/python después de crear ese entorno en el checkout principal (o crear el del worktree con `bb semantic-env`); Playwright se corre sin flock. Orden: (1) adaptador Python con sus pruebas pytest; (2) kimun.lib.rdf.iri y turtle con pruebas puras (test/kimun/lib/rdf/iri_test.cljc, turtle_test.cljc: golden de bytes para una sesión fija que cubre cada regla de `rules`, incluidos literales #xsd/#lang/#inst, una proposición como término, :replaces y los cuatro :how; misma salida en dos corridas); (3) engine/process con prueba de proceso (test/kimun/lib/rdf/process_test.cljc: health, parse con error de sintaxis y su :line, timeout con un timeout corto, rearranque tras matar el proceso); (4) ops del SDK y export-rdf-check sobre la sesión de este repo (kimun/*.clj) con :isomorphic true. Las pruebas que necesitan Python se saltan con un mensaje explícito solo si :semantic/unavailable, y en CI no deben saltarse (el paso de CI crea el entorno). Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md: sci evalúa en el ns actual). Evidencia en runs/subagents/2026-11-30-task-rdf-turtle-y-adaptador/: salidas de las validaciones, export-rdf de este repo (export.trig), export-rdf-check.edn y health.json. REPORT.md lo escribe el coordinador, no el ejecutor. NOTA DE HOST (2026-12-01): <checkout principal> es el checkout de main del repo en la maquina donde corre la tarea; ninguna ruta depende de una maquina. memcap esta en $HOME/bin/memcap en ambas maquinas. Despacho: la tarea se ejecuta con `deskops dispatch start executor`, que crea el worktree y la rama; no se crea otro a mano. Aislamiento de namespaces de sci: basta con que la suite completa corra en un solo proceso (bb test), que ya mezcla todos los namespaces. ACLARACIONES (2026-12-01): (1) Versiones: las que resuelva uv el dia de la ejecucion, fijadas en adapters/semantic/requirements.lock (uv pip compile) y nombradas en el REPORT; rdflib queda en 7.6.0. (2) El resultado de la comprobacion de ida y vuelta usa exactamente las claves {:isomorphic bool :triples n :only-turtle [...] :only-reference [...] :lost [...]}; only_a del lado Python se mapea a :only-turtle y only_b a :only-reference. (3) El nombre de contexto en urn:kimun:context:<nombre> se codifica con porcentaje RFC 3986, igual que los terminos. (4) Los cuatro :how del golden son :declared, :observed, :proposed y :calculated. (5) Cuando una salida Turtle (sin contextos) pierde la separacion por contexto, :lost lleva una entrada {:what :context-separation :id nil :reason "turtle no tiene grafos con nombre; usar TriG"}. (6) En urn:kimun:prop:<id>, <id> es el id de la proposicion que aparece como termino (la interna). Donde las ACLARACIONES contradigan otra parte de la tarea, mandan las ACLARACIONES.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun '(export-rdf-check {:format :trig})' sobre este repo da :isomorphic true y :lost vacío o explicado
- dos corridas de (export-rdf {:format :trig}) dan bytes idénticos (sha256 igual, en la evidencia)

## Done When

_Name the observable condition that makes the task complete._

(export-rdf) produce Turtle/TriG determinista con PROV, XSD y grafos por contexto según una tabla de reglas pública; el proceso Python de adapters/semantic/ responde health/parse/serialize/isomorphic por el puerto SemanticEngine con los errores :semantic/* descritos; (export-rdf-check) da isomorfismo sobre la sesión de este repo; CI crea el entorno; suite, oráculo, include check, anclas y la suite web en verde; evidencia en runs/subagents/2026-11-30-task-rdf-turtle-y-adaptador/.

FILE:instruccion
Cold-bundle de la tarea task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun '(export-rdf-check {:format :trig})' sobre este repo da :isomorphic true y :lost vacío o explicado
- dos corridas de (export-rdf {:format :trig}) dan bytes idénticos (sha256 igual, en la evidencia)

