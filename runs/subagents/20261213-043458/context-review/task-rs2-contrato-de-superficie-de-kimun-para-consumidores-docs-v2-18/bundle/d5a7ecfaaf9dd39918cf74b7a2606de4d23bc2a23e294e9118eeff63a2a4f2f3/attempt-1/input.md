FILE:desk/tasks/task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18.md
---
sldb:
  by: agent
  at: '2026-12-13T04:34:45Z'
  authority: generated
  via: save_document_payload
id: task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/18-superficie-para-consumidores.md
- runs/subagents/2026-12-12-rs2/result-summary.md
- 7d4a098323b58859393d4223fa2c74aabef336ee
depends_on: []
pills: []
files:
- docs/v2/18-superficie-para-consumidores.md
- docs/v2/README.md
- docs/v2/12-ecosistema-y-pendientes.md
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# RS2: contrato de superficie de kimun para consumidores (docs/v2/18)

## Rationale

_Explain why this task exists or the business driver behind it._

Owner 2026-12-12 ratified semantic table and authorized finishing wrapper+consumers outside sldb repo. 12 RS1/RS2: RS2 is the surface contract (operations, types, errors, compat guarantees) written against real consumer usage; prerequisite inventory exists at runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md (deskops 330 sites, pron 75, graph_ui 56, specIR 37, spec2viz 29; most-referenced extract_model_data/render_model_markdown 75 refs). Kimun surfaces today: CLI groups incl. stores ingest --from-v1 (95ba6aa4), serve HTTP, MCP, pkg/plugin mount by kimun.lock.edn (ae7f8510, real deskops plugin E2E verified by coordinator).

## Goal

_Describe the concrete result this task must produce._

docs/v2/18-superficie-para-consumidores.md: the stable consumer contract — for each consumer usage in the inventory, the kimun equivalent (CLI command / HTTP route / MCP tool / plugin package / Python-wrapper entry), envelope+exit-code contract, error types, and explicit non-guarantees; registered in docs/v2/README.md authority table. Every mapping cites code (file:line) or the inventory section.

## Scope

_State what is in scope and what is out of scope._

IN: docs/v2/18-superficie-para-consumidores.md (new), docs/v2/README.md authority-table row, 12 RS2 row status note. OUT: Python wrapper implementation (next task), consumer code changes, D-G.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read inventory + preparacion.md in runs/research/2026-11-15/reemplazo-sldb/. 2) Map each inventoried sldb entry point to kimun surface by grepping src (face/cli commands+specs, face/http routes, face/mcp, ops/ingest, lib/pkg resolver, packages/sldb/*). 3) Write 18 with tables: per consumer, per operation, kimun equivalent + stability class (estable/alpha/ninguna). 4) Register in README table; update 12 RS2 row to done. 5) Validation: bin/kimun include check; grep spot-checks by tester.

## Validation

_List the checks required before this task can close._

- bin/kimun include check
- deskops graph missing --root .

## Done When

_Name the observable condition that makes the task complete._

18 exists covering all 5 consumers' inventoried entry points with kimun equivalents or explicit gaps; README registers it; 12 RS2 row no longer says sin empezar.

FILE:docs/v2/18-superficie-para-consumidores.md
# Superficie de kimun para sus consumidores (contrato RS2)

Contrato de superficie de kimun para quien hoy importa sldb en proceso: qué operación de sldb
tiene equivalente en kimun, en qué superficie (CLI, HTTP, MCP, paquete montado, envoltorio
Python), con qué garantía y qué **no** se garantiza. Se escribe contra el uso real inventariado
en `runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md` (527 sitios de import:
deskops 330, pron 75, graph_ui 56, IR 37, spec2viz 29), no contra la API interna de sldb.

Fila `RS2` de `12-ecosistema-y-pendientes.md`; `RS1` (leer el sldb de hoy, sin reemplazarlo) está
en `kimun.ops.ingest` (`stores ingest --from-v1`). Cada mapeo cita el código de este repo; los
códigos de salida y el envelope son de `06 §1` y siguen valiendo tal cual.

## 0. Regla de anillo para el consumidor

Un consumidor **no** entra por sldb ni por el núcleo de kimun: entra por una superficie.

| Cómo entra el consumidor | Qué puede usar | Regla |
|---|---|---|
| Paquete de Anillo 3/4 montado en kimun (`kimun.lock.edn`) | relaciones y proyecciones declaradas sobre Anillo 1, `(reading …)`, `(def-projection …)`, vistas | sólo depende hacia anillos menores; lo hace cumplir `pkg check` (`src/kimun/face/cli/commands/pkg.cljc:15-26`) y la monotonía de `:ring` (`src/kimun/lib/pkg/resolver.cljc`) |
| Fuera de kimun (envoltorio Python, otro lenguaje) | CLI `kimun …` por subprocess, `serve` HTTP, MCP | el núcleo **nunca** depende del consumidor; nada de kimun importa `sldb`, `deskops`, `pron`, `spec2viz` ni `graph_ui` |

Lo que esta regla prohíbe, explícitamente: un paquete de Anillo 1/2 no puede hacer I/O ni depender
de una cara; un consumidor no puede importar módulos internos de kimun (`kimun.kernel.*`,
`kimun.lib.*`) ni leer `.kimun/` a mano sin pasar por una superficie (ver §5).

## 1. deskops (330 sitios: 181 no-test, 149 test)

| Uso inventariado en sldb | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `stores check --store .sldb --format json` leído como `models[].documents[].{path,name,note}`, `errors[].{code,subject,document,what}` (`inventario §5`) | `kimun pkg check` (paquetes) + `kimun doctor` (hallazgos del desk) + `kimun include check` (deriva git) — **no** hay un `stores check` con esa forma de `:data` | CLI | alpha (forma de `:data` distinta; ver §5) |
| `extract_model_data`, `render_model_markdown`, `validate_model_input_roundtrip` (75 refs, `inventario §2.1`) | `kimun extract`, `kimun render`, `kimun validate` (`src/kimun/face/cli/commands/direct.cljc:91,104,113`; núcleo en `src/kimun/ops/models.cljc:56,66`) | CLI | estable |
| `doc_status`, `track_document_file`, `untrack_document`, `documents_hash`, transacciones de documento (fachada, `inventario §2.3`) | `kimun stores ingest --from-v1 PATH` lee el store v1 **sin trackearlo** (`src/kimun/ops/ingest.cljc`, CLI en `src/kimun/face/cli/commands/stores.cljc:201-210`) | CLI (lectura) | alpha (sólo lectura; no hay escritura a v1, por diseño) |
| lecturas crudas de `.sldb/core/*.yaml`, `store_index.yaml`, mtime como firma (`inventario §6`) | `kimun stores ingest --from-v1` devuelve `{:documents :lost :summary}` con `path`/`hashes` por documento; el motivo de cada pérdida está en `:lost` con vocabulario cerrado | CLI | alpha |
| `load_runtime_documents`, `find_structural`, `where_matches`, `DocumentFilter` (`inventario §2.1`, pron y graph_ui también) | `kimun declare read` (proposiciones del proyecto), `kimun sparql`, `kimun view` | CLI | alpha |
| `bootstrap.py` invoca el CLI sólo si sldb no se puede importar: `models add`, `stores update`, `models list --format json` (`inventario §5`) | no hay verbos equivalentes: la superficie de kimun es declarativa (`declare`), no un espejo de `models add`/`stores update` | — | **ninguna (gap)** |
| `stores sense|health|changed|seen` vía CLI y `GET /stores/*` (`inventario §5`) | `kimun stores sense|health|changed|seen` (`src/kimun/face/cli/commands/stores.cljc`, grupos en `src/kimun/face/cli/main.cljc:32`) y `GET /stores/sense`, `GET /stores/health` (`src/kimun/face/http/routes.cljc:269-270`) | CLI + HTTP | sense/changed estable; health alpha |
| reglas: `rules check --format json` leído como `findings[].code` (`inventario §5`) | `kimun doctor --only` (hallazgos) y `(rules-check)`/hooks declarativos; no hay `rules check` con `findings[]` | CLI | alpha |
| lectura/escritura de `.sldb/runtime/graphs/*.kg.json` (`inventario §6`) | **no hay grupo `graph`** (`bin/kimun graph` → `cli/usage`, exit 6). Más cerca: `kimun view export` para diagramas (Anillo 3) y `kimun stores ingest --from-v1` para leer el `.sldb`; `.kg.json` no tiene formato ni lector | — | **ninguna (gap)** |

## 2. pron (75 sitios: 65 no-test)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `resolve_model_ref`, `describe_model`, `describe_model_fields`, `load_registered_model`, `is_model_registered` | modelos como descriptores EDN; `kimun fields`, `kimun models` | CLI | alpha |
| `add_model`, `add_model_field`, `remove_model_field`, `edit_model_template`, `promote_model_draft`, `validate_model_draft` | no hay edición de modelos por CLI: los modelos se declaran en `kimun/*.clj` y se validan con `kimun validate` / `pkg check` | — | **ninguna (gap)** |
| `Corpus`, `CorpusEntry`, `Hit`, `Matcher`, `cosine`, `DocumentIndex`, `Embedder` (`sldb.api.corpus/matching`, `inventario §2.2`) | **no hay `kimun find`** (`bin/kimun find` → `cli/usage`, exit 6). Más cerca: `kimun declare terms` / `about` / `members` (vocabulario del proyecto) y `kimun sparql` para consultar por predicado; no hay matcher difuso ni embeddings | CLI | **ninguna (gap)** |
| `children`, `descendants`, `neighbors_via`, `parent`, `roots`, `sources`, `targets` sobre `GraphSnapshot` | **no hay `kimun graph`** (exit 6). Vecindad y cierre por `kimun sparql` con property paths (`rdfs:subClassOf+`, `skos:broader*`) y `kimun view`/`view export` para verlo; no hay `GraphSnapshot` propio ni sus verbos | CLI | **ninguna (gap)** |
| `deep_get`, `deep_set`, `deep_delete`, `WherePredicateError` | `kimun fields`, `kimun sparql`; los errores son `:declare/*`/`:query/*` | CLI | alpha |
| `edges_from`, `edges_to`, `rebuild_edges`, `check_edges`, `load_edge_index` | **no existe**: ni `kimun graph` ni `kimun include build` (`bin/kimun include build` → `cli/usage`, exit 6; `include` sólo tiene `check`, `gitignore`, `hook`, `src/kimun/face/cli/commands/include.cljc:132-136`). Las proposiciones viven en el grafo evaluado, no en un índice de aristas que se reconstruya | — | **ninguna (gap)** |
| `store.yaml` commiteado con `version/links/models/predicates/generate/derived/include/graph_backend/policy` (`inventario §6`) | `.sldb/store.yaml` se **lee** (`stores ingest --from-v1`); el include propio de kimun es `kimun.include.edn` (`docs/v2/13`) | CLI | alpha |

## 3. graph_ui (56 sitios: 36 no-test)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `python -m sldb serve` + `GET /views/<name>` con ETag, `GET /health` (`inventario §5`) | `kimun serve` (`src/kimun/face/cli/main.cljc:38`), `GET /health` (`src/kimun/face/http/routes.cljc:268`), `GET /schema`, `GET /graph`, `GET /ast`, `GET /fields`, `GET /extract`, `GET /render` (`:274-281`), `POST /save`, `POST /db/query` (`:278,286`) | HTTP | alpha (no hay `/views/<name>` ni ETag) |
| `load_runtime_documents`, `resolve_indexed_document`, `indexed_model_bases`, `AmbiguousDocument` | **no hay `kimun find`** (exit 6). Más cerca: `kimun declare read` (proposiciones del proyecto) y `kimun fields`; no hay resolución de documento por índice ni `AmbiguousDocument` | CLI | **ninguna (gap)** |
| `build_document_ir_json` | `GET /ast` y `kimun eval '(ast …)'`; `kimun view export` para diagramas | HTTP + CLI | alpha |
| `parse_links`, `split_anchor`, `extract_section` (`sldb.links`) | `kimun declare anchors`, `kimun fields` | CLI | alpha |
| escritura de `.sldb/runtime/mindmap-view.json` (`inventario §6`) | `kimun view export --out`; el archivo es del consumidor | CLI | ninguna (gap) |
| `GET /plugins`, `GET /types/check`, `GET /db/summary` (`repl_plugins_test`) | existen en kimun (`src/kimun/face/http/routes.cljc:283-286`) | HTTP | alpha |

## 4. specIR / spec2viz (37 + 29 sitios)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `sldb.api.notations`: `load_spec`, `validate_spec`, `resolve_view`, `evaluate_projection_view`, `node_id`, `SpecSync` (`inventario §2.2`) | `kimun view` y `kimun view export --notation` (`src/kimun/face/cli/main.cljc:31`), notaciones en `src/kimun/lib/notation/` | CLI | alpha |
| `sldb.mcp.{changes,paging,registry,write}`: `ReadTools`/`WriteTools`, `PROPOSES`/`READ_ONLY`/`WRITES` (`inventario §2.2`) | `kimun mcp` (`src/kimun/face/cli/main.cljc:42`), herramientas `kimun_*` con `:read-only` explícito (`src/kimun/face/mcp.cljc:40-115`) | MCP | alpha (nombres y conjunto de herramientas no son los de sldb) |
| `python -m sldb mcp --extension specir.mcp_extension:register` (`inventario §5`) | no hay extensiones de proceso en `kimun mcp`: los verbos nuevos son paquetes de Anillo 4 | MCP | ninguna (gap) |
| `import sldb.api as api` + `create_document`, `save_document_payload`, `load_runtime_documents` (29 sitios, `inventario §2`) | `kimun extract`/`render`/`validate` y `kimun declare generate` (documentos generados desde proposiciones) | CLI | alpha |
| `sldb.models.notation.diagram_specs.*`, `BaseDiagram`, `DiagramType`, `DiagramStoreEnvelope` (`inventario §2.2`) | las notaciones de `lib/notation/` y `kimun view export`; el envoltorio de diagrama es de spec2viz | CLI | ninguna (gap: no hay clases de diagrama expuestas) |

## 5. El contrato común: envelope, códigos de salida, errores

Todo comando, ruta y herramienta MCP devuelve **un** envelope (`docs/v2/06 §1`,
`src/kimun/ops/envelope.cljc`):

```clojure
{:ok true  :command "stores ingest" :data {…} :warnings []}
{:ok false :error {:type "pkg/check-failed" :message "…" :data {…}} :exit 1}
```

- **Exit codes** (`src/kimun/face/errors.cljc:42-60`, fachada `src/kimun/face/cli/errors.cljc:8`):
  0 ok · 1 `*/missing`, `*/empty` · 2 `*/ambiguous` · 3 rechazo · 4 `*/conflict`, `*/stale`,
  `:store/busy` · 5 store, `:route/*`, markdown, índice · 6 uso · 7 `:plan/rejected` con
  `{:check :capability}` · 70 cualquier otra cosa.
- **Errores son datos, nunca stacktraces**: `:type` es un keyword con namespace, el `:message`
  es el texto de la excepción tal cual (`ex-message`, `src/kimun/face/errors.cljc:83-85`) y `:data`
  es el ex-data reproductor sin `:type` (`cli-data`, `src/kimun/face/errors.cljc:66-69`); el
  envelope lo arma `src/kimun/ops/envelope.cljc:30-31`.
- **`:lost` en vez de silencio**: lo que una lectura no mapea se informa con documento y motivo
  (vocabulario cerrado en `src/kimun/ops/ingest.cljc`), y nunca aborta la lectura entera.
- Un consumidor no debe parsear texto humano ni contar líneas: lee `:ok`, `:data`, `:error.type`
  y `:exit`.

## 6. Envoltorio Python: la superficie que implementará la tarea siguiente

Sólo nombres; nada de esto existe todavía y esta tarea no lo implementa. Se derivan del uso real
(`inventario §2.3`), agrupados por lo que el consumidor hace:

| Módulo/entrada | Nombres | Equivale a |
|---|---|---|
| `kimun.cli` | `run(argv) -> envelope`, `envelope_to_exit(envelope)`, `Envelope`, `KimunError`, `KimunResult` | `kimun …` por subprocess + el contrato de §5 |
| `kimun.ingest` | `ingest_v1(path) -> {documents, lost, summary}`, `Document`, `Lost` | `stores ingest --from-v1` |
| `kimun.models` | `extract(model, text)`, `render(model, payload)`, `validate(model, text)` | `kimun extract|render|validate` |
| `kimun.declare` | `read(project)`, `add(project, form)`, `anchors(project)`, `terms(project)`, `about(project, term)`, `generate(project, check=False)` | grupo `declare` |
| `kimun.packages` | `check(project)`, `list(project, ring=None)`, `mount(lock_path)` | `pkg check`, `pkg list`, montaje por `kimun.lock.edn` |
| `kimun.include` | `check(project)`, `plan(project)` | `include check` |
| `kimun.serve` | `client(base_url)` con `health()`, `sense()`, `schema()`, `graph()`, `ast(doc)`, `extract(doc)`, `render(doc, data)`, `eval_(sexpr)` | `serve` HTTP (`routes.cljc:268-289`) |

Regla para ese envoltorio: **subprocess y envelope, no import de Clojure**; sin estado propio que
pueda divergir del desk; un solo lugar donde se traduce `:exit` a excepción de Python.

## 7. Lo que este contrato NO garantiza

- **Nombres internos.** Ni `kimun.kernel.*` ni `kimun.lib.*` ni `kimun.ops.*` son superficie:
  cambian sin aviso. Lo único estable son los nombres de grupo/subcomando, las rutas HTTP, las
  herramientas MCP y los nombres de §6.
- **Forma exacta de `:data`.** Es estable por comando en lo que la tabla marca *estable*; en lo
  marcado *alpha* puede crecer, y crece con campos nuevos, nunca quitando los citados aquí.
- **Paridad con sldb.** No habrá `stores check` con la forma de sldb, ni `models add`, ni
  `edges rebuild`, ni `rules check`, ni `.kg.json`, ni extensiones de proceso en `mcp`. Los
  gaps de las tablas son gaps decididos por el retiro del store (2026-12-02, `05-estado.md`), no
  deuda pendiente.
- **Escritura sobre un store v1.** `stores ingest --from-v1` es de sólo lectura; ningún consumidor
  puede esperar que kimun escriba en un `.sldb`.
- **`.kimun/`** como formato de datos del consumidor: no hay store propio que leer ni versionar.
- **El envoltorio Python** (§6) no existe: hoy el único camino estable fuera de Clojure es el CLI.
- **`docs/v2/06 §3`** describe grupos retirados el 2026-12-02 (`docs`, `models`, `find`, `edges`,
  `graph`, `semantic`, `corpus`, `sections`, `predicates`, `rebuild-indexes`); la lista viva de
  grupos es `src/kimun/face/cli/main.cljc:26-49`. Este documento manda sobre 06 en cuanto a qué
  existe hoy.

FILE:docs/v2/README.md
# kimun (SLDB v2) — documentos de dirección (al día 2026-12-09)

Índice y tabla de autoridad de la documentación de dirección. `01`–`04` fijan el contrato
técnico; `06`–`08`, `10` y `13` describen el producto; `05` es el estado; `12`, los
pendientes. La historia está en `docs/archive/`.

**Dirección vigente (borradores):** el 2026-11-15 el dueño cambió el marco (kimun ve, sintetiza y genera; la
realidad vive en las fuentes; git para el nivel de archivo) y el 2026-11-16 aprobó un plan. Eso está en
`drafts/sesion-2026-11-15.md` (sus palabras, textuales), `drafts/diseno-declaraciones.md`,
`drafts/diseno-evaluar.md` y `drafts/diseno-generar.md` (los diseños que salen de ellas: borradores del
coordinador, elecciones suyas y no decisiones del dueño) y `drafts/plan-producto.md` (el plan por etapas, con su avance). Son borradores (van en la
tabla de autoridad como punto 0), y son lo vigente para la dirección: donde un documento numerado describe lo contrario, vale el borrador (ver «Mecanismos diferidos o reemplazados»).

## Arquitectura vigente

Dos ejes, y lo que los hace cumplir:

- **Código, por módulos:** `kernel` (los ocho módulos del spec más `base`) → `lib` → `ops` → `face`;
  `drafts/diseno-kernel-en-modulos.md` (2026-11-29). Lo cumple `scripts/check_rings.clj` (`bb lint`).
- **Dato, por anillos:** 0 núcleo canónico → 1 gramática y ontologías → 2 motores derivados sin
  autoridad → 3 proyecciones → 4 caras; con contrato y tests mínimos por anillo:
  `drafts/diseno-anillos-templates-y-paquetes.md` (2026-12-01).
- **Lo que se hace cumplir:** `bb lint` (dependencias, dueños únicos y trinquetes que solo se
  achican), `bb lean` (`formal/lean/`: teoremas de canonicalización, certeza, proyección, clases,
  anillos y equivalencia incremental), `bb test` y `bb budget` (costo de trabajo sobre un desk).

`drafts/arquitectura-anillos-plugins.md` (2026-11-27) está **superado** por esos dos: sus nombres
(`kimun.host`, `kimun.engine`, `kimun.surface`) ya no existen. `AGENTS.md` es solo un índice; no es
autoridad.

## Empieza aquí

`00-nucleo.md` — el núcleo de kimun en una página (proposiciones numeradas al modo del *Tractatus*):
lo que, si cambia, hace que kimun deje de ser kimun. Resume y ordena lo que el dueño fijó; no agrega
decisiones ni corrige a los documentos de abajo, y nombra como abierta D-G (D0 dejó de serlo el 2026-11-15: contrato S–M derivado por el concilio, `14 §21`; pendiente su implementación, `K1`).

## Autoridad

De mayor a menor. Ante contradicción gana el número menor.

0. `principios.md` (adoptados el 2026-11-28; mandan sobre `00-nucleo.md` donde difieran) y, para
   la arquitectura, `drafts/diseno-kernel-en-modulos.md` y `drafts/diseno-anillos-templates-y-paquetes.md`.
0. (borradores, pero lo vigente para la dirección) `drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`, `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md`, `drafts/plan-producto.md`: palabras del dueño, diseños (del coordinador) y plan; ver arriba.
1. `01-orden-filosofico.md`
2. `14-juego-del-lenguaje.md` (borrador estable 2026-10-08; revisa `01 §4` (principio 1), `07` y
   `12 §3`: mientras esas revisiones no se integren en sus documentos, gana)
3. `02-sustrato-computacional.md`
4. `03-estandares-de-codigo.md`
5. `04-superficie-markdown.md`
6. `06-superficies-y-cli.md`, `07-modelos-como-nodos.md`, `08-distribucion.md`,
   `10-escala.md`, `13-include.md` (cada uno dueño de su tema)
7. `05-estado.md` (estado y decisiones vigentes)
8. `tests/promises.md` (evidencia)
9. `desk/atoms/` (`epoch:v2` prevalece sobre los atoms anteriores)
10. `12-ecosistema-y-pendientes.md`
11. `docs/archive/` — material histórico, no autoritativo; nunca corrige a `docs/v2/`

## Documentos

| doc | qué posee |
|---|---|
| `00-nucleo.md` | el núcleo de kimun en una página (Claude y Astra, 2026-10-09; borradores en `drafts/nucleo-*.md`) |
| `01-orden-filosofico.md` | qué es el objeto persistido, las capas S/M/G, las garantías y lo retirado del diseño anterior |
| `02-sustrato-computacional.md` | estructuras, invariantes, runtime, roadmap y el contrato de revisión |
| `03-estandares-de-codigo.md` | anillos de dependencia (`bb lint`), compartimentación, docstrings y tests |
| `04-superficie-markdown.md` | perfil SLDB-MD: CST, AST neutro, render canónico, mapeo al pool, opacos |
| `05-estado.md` | estado actual fechado y la tabla de decisiones 1–47 y las del dueño del 2026-11-15, y las elecciones del coordinador del 2026-11-16 |
| `06-superficies-y-cli.md` | inventario real de la CLI, envelope, códigos de salida y rutas de `serve` |
| `07-modelos-como-nodos.md` | modelos como descriptores EDN en el árbol `models`; frontmatter y segmentos |
| `08-distribucion.md` | topología de repos, toolchain, `bb jar`/`bb release`, layout e instalación |
| `10-escala.md` | formato del store (el vigente es el 4; los anteriores ya no se leen), coste de abrir/leer/escribir |
| `12-ecosistema-y-pendientes.md` | pendientes de kimun, consumidores de v1 y la capa G (`wittgenstein`) |
| `13-include.md` | `kimun.include.edn`: qué versiona un repo en git y el grupo `include` |
| `14-juego-del-lenguaje.md` | **reordenado por tema (`DOC1` / `F18`)**: separa contrato objetivo, estado implementado, decisiones abiertas (`D-G`; `D0` es desde el 2026-11-15 contrato S–M derivado) e historia; integra `P1–P15`, tres capas (`§19`), clases/anclaje vs. generación (`§18`), trackeable vs. trackeado (`§20`), identidad vs. huella Merkle (`§21`, contrato `D0` derivado por el concilio; implementación `K1`) y decisiones `21–46` |
| `16-modelos-como-subgrafos.md` | **spec M1 (Etapa A, diseño objetivo)**: modelos de anclaje vs. generación, selectores EDN sobre substrato tree-sitter (`R3`), herencia de clases e inmutabilidad de contrato (`14 §18`, pendiente de `P1` y `K1` para implementar) |
| `17-estandares.md` | **manual de estándares** (2026-12-03): qué estándar (W3C y otros) cumple cada rol en kimun, su estado y qué pieza de sldb reemplaza; se consulta antes de diseñar cualquier formato, vocabulario o mapeo |
| `18-superficie-para-consumidores.md` | **contrato de superficie para consumidores (`RS2`, 2026-12-12)**: por consumidor (deskops, pron, graph_ui, specIR/spec2viz) qué uso de sldb tiene equivalente en kimun —CLI, HTTP, MCP, paquete montado por `kimun.lock.edn`, envoltorio Python— con su estabilidad (estable/alpha/ninguna), el contrato de envelope y códigos de salida, y lo que **no** se garantiza |
| `tests/promises.md` | promesa normativa de `02`/`04` → test que la prueba |
| `drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`, `drafts/plan-producto.md` | **borradores, pero lo vigente para la dirección** (2026-11-15/16): las palabras del dueño (textuales), el diseño de las declaraciones y el plan aprobado por etapas (con su avance al 2026-11-16) |
| `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md` | **borradores del coordinador** (2026-11-16, elecciones suyas, no decisiones del dueño): evaluar declaraciones como Clojure (lo implementado, con sus «Decidido al implementar») y generar documentos desde las proposiciones (`declare generate` está en curso, no hecho) |
| `drafts/` (resto) | **no autoritativo**: registro de la sesión 2026-10-08/09, **preguntas abiertas al dueño**, análisis previo del 14, dudas de la capa G, IDs a partir de Matrix |
| `runs/research/2026-10-08/` | evidencia de la sesión: spikes R1–R3, dossiers del store, reportes de las tandas A y S |
| `09-evaluador-anclado.md` | archivado en `docs/archive/v2/09-evaluador-anclado.md` (no implementado) |

Diagramas: fuente YAML en `docs/architecture/spec2viz/v2-*.yml`, render en
`docs/architecture/spec2viz/rendered/v2/*.mmd`; se editan en YAML y se vuelven a renderizar
(`spec2viz diagram render … --renderer mermaid`).

## Orden de lectura

Newcomer:

0. Los borradores vigentes de arriba (`drafts/sesion-2026-11-15.md`, `drafts/diseno-declaraciones.md`,
   `drafts/diseno-evaluar.md`, `drafts/diseno-generar.md`, `drafts/plan-producto.md`).
1. `01` (por qué) → `02` (qué) → `04` (la superficie Markdown).
2. `05` (estado y decisiones).
3. `06` (la CLI), `07` (modelos) y `10` (el store en disco).
4. `13` si vas a versionar un repo con kimun.
5. `tests/promises.md` para la evidencia.
6. `12` para lo que falta; `docs/archive/` para la historia.

Agente que retoma: `principios.md` → «Arquitectura vigente» → `00` → los borradores vigentes → `05` (estado) →
`12` (pendientes, leídos a través del plan) → el documento dueño del tema de la tarea.

## Mecanismos diferidos o reemplazados

Una frase por documento; los textos de abajo siguen en sus documentos y no se han reescrito.

- `02 §5` (revisiones encadenadas, historia de archivos en el store) y `10` (árbol Merkle por ruta,
  recolección): describen mecanismos que **rehacen git**; el dueño los difirió explícitamente el 2026-11-15
  (`drafts/sesion-2026-11-15.md §11`); kimun usa git para el nivel de archivo.
- `14 §20` en lo del nivel de archivo (Merkle por ruta de lo trackeado): mismo caso; vale en lo de
  «solo lo anclado importa a nivel de campo».
- `16` en lo de leer como fuentes los Markdown del desk con modelos regenerados (`M2`): reemplazado; lo que
  generaba SLDB pasa a ser materialización desde modelos (`drafts/sesion-2026-11-15.md §4`). Su modo de
  compatibilidad con v1 (`:legacy-v1-template`, `§3.5`) se borró el 2026-11-16.
- `07` (modelos como nodos con la plantilla de v1): el modelo como receta de materialización desde el grafo
  está en `drafts/plan-producto.md`, etapa 5, y en `16`.
- La paridad con v1 está suspendida (`drafts/sesion-2026-11-15.md §8`); sus pruebas y su marcador se borraron el 2026-11-16.
- No existe un documento `11`: el diseño de adaptadores se retiró y el subsistema se borró el 2026-11-15.

Lo retirado del diseño anterior está en `01 §7`.

FILE:docs/v2/12-ecosistema-y-pendientes.md
# Ecosistema y pendientes — inventario (2026-10-09)

> **Nota 2026-11-16 (orden de trabajo):** el orden de trabajo vigente es el de
> `docs/v2/drafts/plan-producto.md` (aprobado por el dueño el 2026-11-16; etapas 0 a 6). Las filas de §1
> se leen a través de él: lo que rehace git a nivel de archivo está diferido (nota «Rehacer git» de §1), la
> paridad v1 está suspendida, y `M2` se redefine (`drafts/sesion-2026-11-15.md §4`). Las filas conservan su
> texto del momento en que se escribieron; abajo solo se corrigen las frases que hoy son falsas.
> Qué entró y qué falta de ese plan al 2026-11-16: «Avance al 2026-11-16» al final de `drafts/plan-producto.md`.

> **Actualización 2026-11-15 (reemplazo de sldb):** el dueño fijó que kimun reemplazará el núcleo
> de sldb y que el wrapper Python se agrega **después** de que kimun esté probadamente
> funcionando (decisión 47). `C2` pasa de retirada a diferida y entran dos filas en §1: `RS1`
> (prueba sobre el sldb actual) y `RS2` (contrato estable de superficie). El análisis de
> preparación, que hoy da «no listo», y el inventario de lo que los consumidores usan de sldb
> están en `runs/research/2026-11-15/reemplazo-sldb/`.

> **Actualización 2026-11-15:** D0 dejó de ser una pregunta al dueño. El concilio derivó de sus
> premisas el contrato de identidad y continuidad para S–M
> (`runs/research/2026-11-15/concilio/d0-contrato-sintesis.md`; `14 §21`). K1 es ahora
> **implementación pendiente** de ese contrato, con decisiones técnicas del equipo, y lo que
> esperaba a D0 espera a K1. G sigue esperando la base S–M y D-G.

> **Actualización 2026-11-14 (estado histórico, superado por la nota del 2026-11-15 de arriba):** las filas D0 y K1 de §1 que dicen «identidad =
> lugar» e «ids por lugar» están superadas por la corrección del dueño en
> `14-juego-del-lenguaje.md`. K1 sigue bloqueada hasta definir identidad en
> positivo y su continuidad. G espera la base S–M. El backlog aún no incorpora
> heartbeat, relaciones/embeddings por unidad ni ejecuciones marcadas; la
> auditoría y el mapa de ambigüedades están en `runs/research/2026-11-14/concilio/`.

> Pendientes abiertos en kimun, quién usa hoy sldb v1 y qué es `wittgenstein` (motor de la capa G).
> El estado y las decisiones vigentes están en `05-estado.md`.

## 1. Pendientes en kimun

### Complemento de cierre (2026-11-14)

La tabla de 2026-10-09 abajo conserva el inventario anterior. El concilio revisó
sus huecos en `runs/research/2026-11-14/concilio/backlog-agy.md` (inventario
exhaustivo) y `backlog-pi.md` (dependencias y pruebas). La auditoría del spec
está en `auditoria-spec.md`; las ambigüedades discriminables en `ambiguedades.md`.
Este complemento no fija prioridades ni decide la identidad por inferencia. *(Estado histórico
del 2026-11-14. Desde el 2026-11-15 la identidad en S–M sí está derivada: el dueño aclaró que sus
premisas ya estaban fijadas y el concilio dedujo de ellas el contrato de `14 §21`, rotulando
sus reglas como inferencias del concilio.)*

| frente | tareas para cerrarlo | depende de | evidencia de cierre |
|---|---|---|---|
| Autoridad y contratos | integrar la dirección 2026-11-14 en `01`, `02`, `05`, `12`, `14`; implementar el contrato D0 ya derivado (`K1`) y sus casos de continuidad; distinguir nodo, observación y ancla | corrección del dueño; mapa de ambigüedades | contrato único S–M con casos de editar, mover, copiar, dividir, fusionar, borrar y cambio de contrato |
| Sensor y store | K2a/K2b (cortes C2a/C2b/C4/C5 implementados), K6, K8, K3, anclas CST, caché verificable, origen de señales, coste incremental | contrato S–M; K2b y anclas dependen de K1 | árbol Merkle por ruta sobre lo trackeado (`C5`: esquema de rutas 2, un nodo por directorio); mutación local visible y reconciliable sin pérdida silenciosa; pendiente el coste dentro de un directorio ancho |
| Modelos y código | P1, M1/spec 16, M2, S1, superficie de código; separar anclaje de generación | contrato S–M; implementación de M1 depende de P1 y K1 | documento y función de código clasificados, anclados, consultables y regenerables |
| Relaciones y continuo | tipar relaciones jerárquicas, horizontales, métricas y recursivas; consulta por unidad; embeddings por unidad y actualización asíncrona | K1 (contrato D0 derivado) y contrato de relaciones | relaciones declaradas recorribles; vecindad continua visible con modelo y vigencia identificables |
| Heartbeat y respuestas | estabilizar señal, daemon de recálculo, cursores/épocas y consumo asíncrono, causalidad sin bucles | `stores sense` es primer corte; contrato del heartbeat y sensor S–M | cambios externos y resultados internos se observan sin ejecutar acciones en el daemon; reinicio y repetición cubiertos |
| Ejecuciones marcadas | definir recibo, resultado, dependencias, verificador e invalidación | contrato S–M y canal asíncrono | resultado histórico y vigencia actual distinguibles en un caso reproducible |
| G | T01, D-G, G1–G3, K7 y consultas justificadas sobre contextos | cierre de S–M; fuentes de `wittgenstein` | fixtures contextuales y trazas de soporte; sin inferencia entre contextos por coincidencia de texto |
| Operación y vista | C1/F25, K5, seguridad, CI/release reproducible, piloto y vista del circuito | contratos de alcance y capas correspondientes | (`C2/API` se retiró el 2026-11-15 y quedó diferida el mismo día, decisión 47; ver filas `RS1`, `RS2` y `C2`) suite, oráculo, include check, fallos inyectados, bundle limpio y recorrido visible del cambio a la respuesta. **Avance (T-V1, 2026-11-15):** `scripts/tour_mutation.sh` + transcript a nivel documento (mutación, señal, salud, decisión simulada por el guion, K6, re-anclaje declarado, latido), `runs/subagents/2026-11-15-TV1/`; la vista del circuito más allá de eso sigue pendiente. **Avance (V1, 2026-11-15):** `GET /stores/sense` y `GET /stores/health` en `serve` (lecturas puras, mismo `:data` que la CLI; `06 §4`), `runs/subagents/2026-11-15-http-sense/`. **Avance (R1, 2026-11-15):** `bb release --local-bb` da el mismo `.tar.gz` y `SHA256SUMS` en dos corridas (orden, mtime, uid/gid, `gzip -n` y jar normalizados; `SOURCE_DATE_EPOCH` o 1980-01-01), `runs/subagents/2026-11-15-release-determinism/`; siguen pendientes el sha256 pinado del pod y el zip de windows sin verificar. **Avance (release-pod, 2026-11-16):** el bundle linux-amd64 lleva el pod y lo registra en `MANIFEST.edn`; una plataforma sin pod propio falla o usa `--without-pod` explícito; el job de CI que compila el pod está escrito y no se ha ejecutado; el resto de las plataformas queda fuera de lo publicable, `runs/subagents/2026-11-16-release-pod/`. **Avance (C1 fase 1, 2026-11-15):** matriz de caché fría `test/kimun/cli/cold_cache_test.cljc`: 47 de 49 lectores dan la misma respuesta con `cache/` borrada; `journal verify` (falla con `store/corrupt`: falta el plan resuelto en `cache/plans`) y `journal show` (pierde texto y `:ops`) no; sin arreglos todavía, `runs/subagents/2026-11-15-cold-cache/`. **Avance (F1, 2026-11-15):** fallos inyectados entre el commit y la escritura del archivo (`test/kimun/cli/fault_injection_test.cljc`): queda warning `docs/file-not-written` y `stores health` pasa a `needs-human`; `stores update` no lo repara; reintentar `docs update NAME --set …` converge; hallazgos abiertos en `runs/subagents/2026-11-15-F1-fault-injection/`. **Avance (S1, 2026-11-15):** auditoría de seguridad de `serve` solo como evidencia, sin cambios en `src/`: 5 pruebas de lo ya especificado (`test/kimun/surface/http/security_test.cljc`) y una tabla de vectores no especificados (rutas fuera del proyecto, bind no-loopback sin token, escritura cross-origin, tope de cuerpo) cuya decisión espera al dueño (`docs/v2/drafts/preguntas-abiertas.md`, fila `SERVE`), `runs/subagents/2026-11-15-S1-serve-security/` |

**D0, actualización 2026-11-14:** el dueño fijó dos etapas, `anchoring` y
`hecho detectado`, y distinguió realidad de hecho. La separación conceptual
permite especificar y avanzar en la sensorización de la primera etapa (K2a,
K6, K8 y S1) sin cambiar identidad del kernel. **2026-11-15:** el contrato positivo
de identidad y continuidad ya está derivado por el concilio (`14 §21`); K1, K2b y S2
esperan su implementación, no una respuesta del dueño.
Los informes del concilio están en
`runs/research/2026-11-14/concilio/d0-dos-etapas-{claude,agy,pi}.md`.

El primer daemon de latido está implementado en `stores heartbeat`
(`runs/subagents/2026-11-14-heartbeat/`): recalcula y emite señales sin ejecutar
respuestas. Su revisión independiente está en
`runs/research/2026-11-14/concilio/review-heartbeat-pi.md`; la integración
asíncrona, el coste incremental y la cobertura topológica completa siguen abiertos.

### Qué bloquea qué (2026-10-09)

No hay prioridades: todo lo de esta lista se hace. El grafo dice qué depende de qué, para trabajar en
paralelo sin romper invariantes. Registro de la sesión: `docs/v2/drafts/sesion-2026-10-08-09.md`.

**Invariantes que ningún trabajo puede romper:** `bb lint` (anillos de `03 §1`) y `bb test` en verde;
paridad v1 suspendida durante la rearquitectura (`docs/v2/drafts/sesion-2026-11-15.md`);
`bin/kimun include check` limpio; todo `bb`/script pesado bajo `memcap` (`AGENTS.md`). `bb oracle`
(ids canónicos) solo puede cambiar dentro de K1, y a propósito.

> **«Rehacer git» queda EXPLÍCITAMENTE diferido (dueño, 2026-11-15):** el monitoreo hasta el nivel
> de archivo «es básicamente lo que hace git»; hay dos opciones, rehacer git y utilizar git, hacen
> falta ambas «porque responden cosas distintas, pero por ahora dejemos el rehacer para después».
> Por ahora kimun **usa git** para saber qué archivos cambiaron, y solo monitorea por su cuenta
> **dentro** de los archivos, lo que está anclado. Todo lo de esta tabla que es rehacer git —el
> árbol Merkle por ruta y su fan-out (`K2a`), el índice mmap y las aristas por documento (`K2b`),
> recolección (`K5`), revisiones y log —los packs (`K4`) y el journal se borraron el 2026-11-16—, queda **diferido**: no se sigue
> construyendo hasta que el dueño lo reabra. Contexto y citas: `docs/v2/drafts/sesion-2026-11-15.md
> §11`; diseño en curso: `docs/v2/drafts/diseno-declaraciones.md`.
>
> **Paridad v1 suspendida (dueño, 2026-11-15):** «olvidémonos de la paridad con v1 hasta que
> terminemos esta "rearquitecturización" que estamos haciendo». Mientras dure, «paridad v1 sin
> brechas» **no** es un invariante: las pruebas de paridad se borraron el 2026-11-16 (`5ed1deed`); un corte de
> la rearquitectura que cambie el comportamiento a propósito ajusta lo que lo fija diciéndolo,
> en vez de conservar un quirk de v1. Siguen valiendo `bb lint`, `bb test`, `bb oracle` e
> `include check`. Contexto: `docs/v2/drafts/sesion-2026-11-15.md`.

| id | trabajo | depende de | dónde está descrito |
|---|---|---|---|
| D0 | **contrato S–M derivado por el concilio (2026-11-15); no hay pregunta pendiente al dueño**: la unidad es el hecho detectado con identidad propia; el anclaje es su referencia vigente; la continuidad uno a uno conserva la unidad y lo demás crea unidades nuevas con linaje declarado. Reglas = inferencias del concilio. La fila anterior («identidad = lugar») quedó sustituida por la corrección del dueño del 2026-11-14 | — | `14 §21`, decisión 46, `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md` |
| K1 | **cinco cortes (2026-11-15)**: K1a arrastre de identidad de documentos al reconstruir; K1b re-anclaje y cierre declarados a nivel documento (`docs reanchor`, `--reason`); K1c unidades de campo de documentos tipados; K1d un rebuild conserva el árbol `models` y la versión y el contrato de cada modelo; **K1e unidades de sección y bloque marcadas por declaración** (`docs mark\|unmark\|marks`: id propio, anclaje de `S2a` en el descriptor, estados `anchored\|mutated\|ambiguous\|missing` con candidatos, sin decidir continuidad). Pendiente: campos anidados e ítems, cierre y linaje de unidades de campo, mover una unidad entre documentos, copiar/dividir/fusionar, identidad de modelos como unidades (decisión de `M1`), estados de marcas en el sensor **K1f (2026-11-15):** cierre declarado de unidades de campo (`docs unmark ID --reason`) y traslado declarado de una unidad —marca o campo— a otro documento con el mismo id, en una revisión (`docs mark OTRO --unit ID --from NOMBRE`); un campo solo se traslada donde el destino no tiene unidad. Siguen pendientes: renombrar un campo en el mismo documento, linaje entre unidades y copiar/dividir/fusionar (esperan al dueño), campos anidados e ítems de lista, el sensor, y la identidad de modelos como unidades. K1 no está cerrado. **K1h (2026-11-15):** las claves anidadas de campos estructurados y los ítems de campos lista de documentos tipados se marcan por declaración (`docs mark NOMBRE --field F --index N` o `--path a.b`), con los estados, candidatos, re-anclaje, cierre y traslado de K1e/K1f; nada se acuña solo debajo del primer nivel; cerrar la unidad de un campo no cierra las marcas de sus ítems. Con esto, de la lista de pendientes de K1 salen «campos anidados e ítems de lista»; siguen el resto. | D0 (contrato S–M derivado) | `14 §21`, `runs/subagents/2026-11-15-K1{a,b,c,d,e}/`, `runs/subagents/2026-11-15-K1f/`, `runs/subagents/2026-11-15-K1h/` |
| K2a | **parcial (cortes `C2a`, `C2b`, `C4` y `C5` implementados; quedan límites de coste)**: planes fuera del CAS (`f837069d`), mapa durable de rutas (`3b2d6d5d`..`790007e2`), mantenimiento desde `surface.docs` (`ff9d44c3`, `b776ae42`), cobertura (`2c56e680`) y **árbol Merkle por ruta `C5` (`b4931b7c`)**. El mapa es de esquema 2, el único que se abre (`10 §11.2`): un nodo por directorio, una escritura reescribe los nodos de su camino, `open` valida solo el nodo raíz y el diff baja por donde los hashes difieren. **Pendiente:** no hay fan-out dentro de un directorio (cada nodo del camino se rehashea y reescribe entero: un directorio plano cuesta en proporción a sus hijos); enumerar rutas y la cobertura leen el árbol entero; sin medición en un store real; Las hojas por campo (`14 §20`) son de `K1`/`D0`, no de este corte | — | `14 §19–§20`, decisiones 43–44, `10 §11`, `10 §11.2`, `runs/subagents/2026-11-14-k2a-*`, `2026-11-14-C2b/`, `2026-11-15-C5/` |
| K2b | store estable: sin índice mmap por ids internos ni las tres aristas redundantes por documento (espera a K1, no al dueño) **Medido, no iniciado (K2b-0, 2026-11-15):** sobre un store sintético de 500 documentos los cuatro mmap pesan el 31,7 % de los objetos y las tres aristas por documento el 30,9 % (54,2 % lo atribuible a las aristas con sus índices); la historia multiplica el mmap, no las aristas; solo la arista al archivo guarda información sin otra copia (`:parse-contract`, `:ancestors`) e `:incidence` se deriva de `:edges`. Retirar aristas no cambia el formato; retirar un mmap sí cambia la forma de la Revisión. El texto no dice a cuál de los cuatro mmap se refiere, y no se halló dependencia técnica con K1: ambas cosas esperan al dueño. | K1, K2a | `14 §20` (diagnóstico del formato 4), `runs/subagents/2026-11-15-K2b-0/` |
| K3 | **cerrada (2026-11-14)**: documentos sin modelo registrados bajo la clase genérica `generic/md`, `untrack\|delete` y resolución conjunta con tipados (`076be35b`, `43d9db6d`) | — | `14 §18`, decisión 41, `06 §3`, `runs/subagents/2026-11-14-K3/`, `2026-11-14-K3-untrack/` |
| K5 | índice de nombres y GC. **Pendiente:** el inventario de objetos no alcanzables que hubo (`stores unreachable`) se retiró (vive en el historial git); borrar (exige lock de escritura y volver a mirar), política de retención de historia (hito 8 de `02`), índice de nombres | K2a | `10 §4`, `10 §5`, `10 §7`, `runs/subagents/2026-11-15-K5/` |
| P1 | **parcial (primer corte `70b8abe9`, `runs/subagents/2026-11-15-P1/` + fix `971b6b2c`)**: `kimun.graph.*` en paquete aparte con regla de anillo en `bb lint` y cruce declarado `kimun.surface.semantic` → `kimun.graph.io`; mover `models.*`, `semantic` y `edges` espera `M1`/`K1` **P1b (2026-11-15):** `kimun.surface.edges` y la exportación de `semantic` pasaron al paquete del grafo (`kimun.graph.edges`, `kimun.graph.export`) sin cambio de comportamiento; `pending-graph-crossings` quedó vacía y la base ya no requiere nada del grafo. Siguen en la base `kimun.surface.models.*` y el DAG de etiquetas de `semantic`, porque la base los requiere (y `selector-cst` requiere `kimun.host.treesitter`, que el anillo del grafo no admite): dónde va esa línea es pregunta al dueño (`03 §1`). | — (corte restante ← `M1`/`K1`) | `14 §19`, decisión 43, `03 §1`, `runs/subagents/2026-11-15-P1b/` |
| M1 | **spec 16 redactado** (`16-modelos-como-subgrafos.md`): modelos de anclaje y de generación, selector EDN sobre tree-sitter, herencia de clases; features de v1 sí, bugs no. **M1a (2026-11-15): forma, jerarquía y composición del descriptor spec 16** (`kimun.surface.models.subgraph`, puro; sin store ni CLI). **M1b (2026-11-15):** `kimun.surface.models.compile/template->spec16` compila el `:template` v1 a selector + proyección `:markdown/v1` como vista derivada (`runs/subagents/2026-11-15-M1b/`). **M1c (2026-11-15):** `kimun.surface.models.selector/extract-selector` es el motor de selectores EDN (modo legacy; el intérprete se movió sin cambios desde `extract.cljc`, que delega; un paso sin `:outer-type` ahora falla con `:models/invalid`), `runs/subagents/2026-11-15-M1c/`. **M1d (2026-11-15):** modo `:strict` de `extract-selector` (campo requerido sin su sección = `:validate/missing`; sección presente y vacía = `""`, también en campos opcionales); el default sigue en `:legacy-v1-template`; el quirk de `TaskDoc` de `16 §3.5` no se reprodujo, `runs/subagents/2026-11-15-M1d/`. **M1f (2026-11-15):** `models define` acepta descriptores spec 16 (excluyente con el `:template` v1; `:document-role :generated` se rechaza nombrando F10), `models check` valida base ausente y ciclos, `models list --isa BASE` consulta la jerarquía, y el descriptor v1 conserva su dirección, `runs/subagents/2026-11-15-M1f/`. M1i (2026-11-15): pasos de selector C3–C5 leídos del CST (`kimun.surface.models.selector-cst`: sección en cualquier posición, lista anidada con profundidad, tabla en filas; sin pod, `docs/parser-unavailable`); la forma de esos pasos y de su salida sigue el fixture y R3 como inferencia, y `subgraph/validate!` aún no los admite en un descriptor. M1a-pasos (2026-11-15): `subgraph/validate!` admite los pasos C3–C5 (solo exige `:key`) y `compose-selector` los deja sin índice, en orden de declaración; la «unión por clave» de `16 §4.2` no está implementada. M1j (2026-11-15): `kimun.surface.models.capture/capture-selector` entrega por campo `{:value :path :spans :leaf-hashes}` con localizadores y huellas de S2a, sin identidad; sin rangos si la capa de bloques no casa uno a uno con el AST; las coordenadas de pasos CST no tienen prueba directa. M1g (2026-11-15): `docs track\|update` aceptan clases spec 16 y extraen con el selector compuesto en el `:compat` declarado; el documento registra en la evidencia de su ancla la clase exacta y los ancestros con que se compuso (inferencia del equipo sobre `16 §4.3`), y redefinir la clase o un ancestro lo deja `:superseded` sin cambiar su payload; el sensor, `find` y el índice leen esos documentos; `docs create`, las mutaciones de `fields` y `sections fields` se rechazan declaradas (esperan `M2`). M1h (2026-11-15): el contrato de lectura (K6) de un documento spec 16 registra, como versión 2, sustrato, perfil, `:compat`, ancestros y la huella del selector compuesto; editar un selector propio o heredado se sensa como `contract/changed` (una sola señal con `:superseded`) y lo repara `stores update` releyendo el archivo; v1 y genéricos conservan su contrato byte a byte. spec16-lectores (2026-11-15): ningún comando revienta ni calla ante un store con una clase spec 16 (matriz de unos 100 comandos y 47 rutas HTTP); `fields schema` lee los campos compuestos, `include build` construye esos documentos, y lo que necesita renderizador se rechaza declarado. **Pendiente** (`runs/research/2026-11-15/planes/M1-plan.md §2`): M1e (proyecciones de generación; hay un corte sin integrar, retenido por la pregunta `M1e` de `docs/v2/drafts/preguntas-abiertas.md`), M1k (identidad propia de los modelos) y M1l (referencia por id y `isa?` en consultas) | — (spec redactado); implementación ← P1, K1 (contrato D0 ya derivado) | `16-modelos-como-subgrafos.md`, `14 §18`, decisiones 41–42, `runs/research/2026-10-08/R3-report.md`, `test/fixtures/models/spec16_examples.edn`, `runs/subagents/2026-11-15-M1a/`, `runs/subagents/2026-11-15-M1c/`, `runs/subagents/2026-11-15-M1d/`, `runs/subagents/2026-11-15-M1f/`, `runs/subagents/2026-11-15-M1i/`, `runs/subagents/2026-11-15-M1a-pasos/`, `runs/subagents/2026-11-15-M1j/`, `runs/subagents/2026-11-15-M1g/`, `runs/subagents/2026-11-15-M1h/`, `runs/subagents/2026-11-15-spec16-lectores/` |
| M2 | **redefinida (dueño, 2026-11-15, `drafts/sesion-2026-11-15.md §4`):** los documentos que generaba SLDB pasan a ser materializaciones desde modelos; los documentos fuente del desk son fuentes como en cualquier proyecto. Ya no es regenerar los modelos del desk para leer sus Markdown como fuentes (el corte M2a, guardado, no se integra). Texto anterior: «regenerar los modelos del desk (borrados el 2026-10-09 para dejar una versión estable)» | M1 | `desk/`, `kimun.include.edn` |
| S1 | **cerrada (2026-11-15)**: base del parser M fase 2 en SLDB-MD (`65ca4b5f`, `6930afa8`, `735/735` idénticos); el ~3 % en Markdown libre era la medición histórica de `66ff1e9c` (vista pod-driven). Con la reconciliación conservadora la divergencia de AST es **0/500 y 0/3000** documentos muestreados, igual que `1099/1099` en corpus + desk; lo que queda es cobertura pod-driven (619 bloques de 500 documentos no adoptados, clases medidas) y pasa a `S2` fase 3 | — | `04 §11.2`, `14 §13`, `runs/subagents/2026-11-15-S1/` |
| S2 | **partida en dos (2026-11-15, inferencia del equipo) para no hacer ciclo con `K1`:** `S2a` — anclas CST como **evidencia, sin identidad** (localizador + huella por nodo estructural, recomputable, sin cambio de formato); `S2b` — anclas que referencian ids de unidad y el mapeo de code points a grafemas. Entre ambas va `K1e` (**hecho**, 2026-11-15: `docs mark`). **S2a implementado (2026-11-15)**: `docs anchors` + `kimun.surface.markdown.anchors` (localizador, huella y, cuando la capa de bloques concuerda 1:1 con el AST, líneas y bytes); `K1e` hecho (ver fila `K1`), `S2b` pendiente **Avance (S2b-cp, 2026-11-15):** `kimun.surface.markdown.offsets`, función pura sin cablear a ningún comando: rango en code points ↔ rango en grafemas NFC sobre el texto dado; un corte dentro de un grafema o fuera del texto vuelve como error tipado, no se ajusta (elección pendiente del dueño). Falta el adaptador del productor externo y el mapeo documento→hoja. **Avance (S2b-r, 2026-11-15):** un rango `[S E)` de grafemas del texto plano NFC de un párrafo o encabezado se marca por declaración (`docs mark NOMBRE --locator B --range S:E`), como una clase más de localizador de las marcas de K1e, con sus estados, candidatos (todo lugar del documento con ese subtexto), re-anclaje, cierre y traslado, y fuera de toda huella. Se rechazan declarados el rango vacío y los bloques sin texto plano. Pendiente de S2: anclas como extremo de aristas y el productor externo en code points cableado a un comando, ambos a la espera del dueño (`preguntas-abiertas.md`, fila `S2b-anclas`). | `S2a` ← `S1`, `K6` (cumplidas); `K1e` ← `S2a`; `S2b` ← `K1e` | `runs/research/2026-10-08/R2-report.md §5`, `14 §13`, `runs/subagents/2026-11-15-S2a/`, `runs/subagents/2026-11-15-S2b-cp/`, `runs/subagents/2026-11-15-S2b-r/` |
| G1 | capa G: leer fuentes (paper, wittgenstein, Tractatus) y reescribir el spec sobre sentido × verdad | K1 (contrato D0 ya derivado), D-G, M1, T01 (cerrada) | `docs/v2/drafts/capa-g-dudas.md`, `runs/research/2026-10-08/spec15/` (borrador previo, solo referencia) |
| G2 | consulta Datalog (Datalevin pod + respaldo in-process) | G1 | `runs/research/2026-10-08/R1-report.md` |
| G3 | embeddings sobre anchors (modelo multilingüe) | G1, K2a | decisión 38 |
| C1 | **cerrada (2026-11-14) y borrada (2026-11-15)**: selfdoc, la guarda de before-image y el chequeo de actualidad `source-graph-check` / `python-check` vivían en el grupo `adapters`, que se borró junto con `python/` (decisión del dueño, 2026-11-15; historial git). Ya no existen ni sus pruebas | — | `docs/v2/drafts/sesion-2026-11-15.md` |
| RS1 | **prueba sobre el sldb actual (2026-11-15, sin empezar)**: mostrar que kimun funciona sobre un store real de hoy antes de exponerle nada a los consumidores. **Criterio propuesto por el equipo** (a) `migrate --from-v1` corre contra el `.sldb` actual de sldb y de un desk de deskops, con cada documento no migrado explicado (**`migrate --from-v1` se borró el 2026-11-15: hay que rehacer la migración**); (b) conformidad contra la suite actual de sldb, no la línea base v1 de septiembre, con las desviaciones deliberadas listadas como en `tests/parity-v1.md`; (c) formato 4 con esquema de rutas 2 medido en ese store: reconstrucción completa, actualización sin cambios, actualización con un documento cambiado y arranque del CLI, comparados con las medidas de sldb; (d) lo que el store real use y kimun no tenga (`stores build --check`, documentos índice, documentos YAML, `mcp`, `views`) queda portado o descartado por escrito; (e) lecturas con caché fría y fallos inyectados sin hallazgos abiertos | `M1` (motor de modelos), `K1`; (c) además `K2a` | decisión 47, `runs/research/2026-11-15/reemplazo-sldb/preparacion.md`, `sldb-rendimiento.md`. **Criterio aprobado por el dueño el 2026-12-12: «dale, pero no vamos a reemplazar sldb ahora»** — el criterio de la prueba queda aprobado y el reemplazo de sldb queda **diferido**, no ejecutado. |
| RS2 | **contrato estable de superficie para consumidores (2026-11-15, sin empezar)**: qué operaciones, tipos, errores y garantías de compatibilidad ofrece kimun a quien hoy importa sldb en proceso, escrito contra el uso real y no contra la API interna de sldb. Insumo listo: el inventario de módulos, nombres, firmas, llamadas por subprocess y lecturas directas de `.sldb/` de cada consumidor. Es documento de contrato (su lugar en la tabla de autoridad se decide al redactarlo); el código es `C2` | `RS1` | decisión 47, `runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md`, `06 §5`. **Hecho el 2026-12-12:** el contrato está escrito en `docs/v2/18-superficie-para-consumidores.md` —por consumidor, cada uso inventariado con su equivalente en kimun (CLI, HTTP, MCP, paquete montado, envoltorio Python), su estabilidad y los gaps decididos—; la implementación del envoltorio Python es la tarea siguiente. |
| C2 | **diferida (2026-11-15, decisión 47 del dueño)**: wrapper Python para los consumidores, que implementa el contrato de `RS2`. Se agrega solo después de que kimun esté probadamente funcionando. (`python/` y su `README.md` ya no existen: se borraron el 2026-11-15.) Historia: la fila se retiró el 2026-11-15 por decisión del dueño; era «cliente Python y rutas HTTP de graph_ui (`/kgdb/snapshot`, `/models/promote`)». Motivo: las rutas están retiradas (`docs/v2/tests/parity-v1.md`, `06 §5`), el cliente no existe ni está especificado (`06 §6`) y kimun no tiene consumidores en código; `graph_ui` queda como consumidor de v1. Ese motivo sigue valiendo para las rutas de `graph_ui`, que no vuelven con esta fila | `RS2` | decisión 47, `06 §5–§6`, `08`, `docs/v2/tests/parity-v1.md` |
| T01 | **cerrada (2026-11-14)**: manifest de inclusión `C01–C28` (Wittgenstein `W1` + `W2`) con `required`/`deferred`/`excluded`, fixture Curie/Franklin y controles negativos | — (documentación) | `docs/v2/tests/wittgenstein-manifest.md`, `test/fixtures/wittgenstein/manifest.edn` (`test/kimun/wittgenstein_manifest_test.cljc`) |
| K6 | **implementada para Markdown (digest `555b2dbc` + `rebuild-mismatch`)**: `10 §11.1` completo para documentos tipados y genéricos (`source/*` vs `contract/changed` vs `contract/rebuild-mismatch` con recálculo puro en memoria sin escribir en `<store>/cache/`); solo queda la extensión a documentos de código cuando se implemente `M1` | — (`M1` para selectores de código) | `10-escala.md §11.1`, `docs/reviews/wittgenstein-superset/reviews/02-findings.md` F08, `proposals/03-store-and-authority.md`, `runs/subagents/2026-11-14-K6/`, `runs/subagents/2026-11-15-k6-rebuild-mismatch/` |
| K7 | licencia de inferencia/ruteo separada del alcance de búsqueda (stores enlazados y tags globales no autorizan cruces de contexto) | G1 | F22 |
| K8 | **cerrada (2026-11-14)**: nombres cualificados por ruta; el nombre corto es alias (`docs/ambiguous` ante colisión; `bcd85a53`, rutas en `ff9d44c3`) | — | F23, `06 §3`, `runs/subagents/2026-11-14-K8/` |
| DOC1 | **cerrada (2026-11-15)**: `14-juego-del-lenguaje.md` reordenado por tema (`Tema I–VI`, adendas `§16–§21` integradas, separación por estratos e histórico) | — | F18 (`14-juego-del-lenguaje.md`, `test/kimun/doc14_contract_test.cljc`, `runs/subagents/2026-11-15-doc1-spec14-por-tema/`) |

Insumo de G1: la revisión `docs/reviews/wittgenstein-superset/` (propuestas P4 grafo contextual y P5 T02–T13), `tests/wittgenstein-manifest.md` (`T01`) y la respuesta `respuesta-claude.md`.

`K2a` (cortes `C2a`/`C2b`/`C4`/`C5` en `main`) ya no es trabajo en curso: rehacer git está diferido (nota de §1) y su coste dentro de un directorio ancho no se sigue. Ya implementadas en `main` para su alcance actual: `K3`, `K6` (digest + `rebuild-mismatch` en Markdown; código espera `M1`), `K8`, `C1`, `T01`, `DOC1`, `M1` (spec), `S1` (2026-11-15), primer corte de `P1` (`70b8abe9`), caché verificable por hash (`5d69f5c2`). (`K4`, los packs, y el inventario de `K5` se retiraron: viven en el historial git.) `K1` es la implementación del contrato D0 (derivado por el concilio el 2026-11-15; no espera al dueño) y lleva dos cortes a nivel documento: `K1a` (`aac04b59`) y `K1b` (`648adb02`); su parte de fondo, las unidades debajo del documento, no está empezada. Esperan a `K1`: `K2b`, resto de `P1`, `S2` (fase 3) y la implementación de `M1`. `G1` espera además `D-G`, que sí sigue abierta para el dueño.

### Deuda de diseño y experimentos

- **Parser Markdown**: sin deuda abierta. `blocks/parse` y `kimun.lib.markdown.cst-ast` son
  **pod-only**: leen con el pod tree-sitter (decisión 29) y con nada más. Sin pod no hay
  lectura de Markdown y los dos lanzan `:markdown/parser-unavailable` (`src/kimun/lib/markdown/blocks.cljc`
  `unavailable!`/`parse-pod`; `src/kimun/lib/markdown/cst_ast.cljc:283-295`). **Decisión 11
  cumplida el 2026-12-11** (`40331019`, cerrada en `53a794fb`): el parser in-process, su
  bandera `KIMUN_PARSER=treesitter` (decisión 13) y el oráculo diferencial con su test de
  paridad están borrados; `grep -rn parse-native src test` no devuelve nada.
  Donde el pod y el perfil difieren manda el pod (decisión 13a), como fija
  `test/kimun/lib/markdown/cst_ast_test.cljc` (`freeform-divergences-golden`). Lo que queda de
  la fase 3 (rangos de bytes e ids de nodo del CST) no es deuda de paridad: ver `04 §11.2`.
- **Composiciones del descriptor**: la clave es la de v1 (`:py/compositions`), aceptada junto
  a `:compositions`; `07 §2` propone `{:model :field :order}`.
- **Concesiones de M/G**: `:symbol` y `:fact` resuelven por existir en el CAS, porque todavía
  no viven en árboles `:context` (`02 §6.2`).
- **Fuera del perfil Markdown**: `_` como énfasis, tablas, footnotes e imágenes (`04 §11`).
- **Board legado**: `desk/tasks/Board.md` no es editable por CLI.
- **Tree-sitter como pod**: el pod existe y es el parser de la capa M
  (`kimun.host.treesitter`, `pods/treesitter`, decisión 29). Falta el parseo de **código**
  como superficie de modelos (no hay adaptadores: el subsistema se borró el 2026-11-15, hoy no hay
  lector de símbolos sobre el pod) y la fase 3 (ids de nodo del CST como anclas).

## 2. Consumidores y superficies

**kimun no tiene consumidores en código.** Aparece solo en documentos (pron, legos, graph_ui,
iso-lab, knowledge). El único store `.kimun/` que existe hoy en `/home/jp/proyectos` es el
desk de este repo, que se construye al vuelo (`13-include.md`).

| consumidor | cómo usa sldb v1 | store propio | último commit |
|---|---|---|---|
| deskops | librería profunda (`sldb.store.*`, `sldb.cli.*`, `runtime.validation`) + CLI `doctor` | 267 docs | 2026-10-05 |
| pron | librería profunda (`sldb.api`, `query_engine`, `store.io`) | 686 docs | 2026-10-03 |
| legos | librería + CLI | 230 docs | 2026-10-01 |
| TraderBot | librería + kgdb | 523 docs | 2026-09-20 |
| gemini_test | librería + CLI; despliegue Modal | 6 stores | 2026-09-16 |
| VSM viewer | modelos + `stores check` | 81 docs | 2026-10-03 |
| spec2viz | librería + lee `.sldb/runtime/knowledge_graph.kg.json` | 115 docs | 2026-09-09 |
| hum-core, hum | librería (**rota**) + CLI | 1 / 5 docs | 2026-09-20 / 08-19 |
| wittgenstein | `paper_v2` (pipeline de papers) | 5 stores | 2026-10-01 |
| AntonIA (`AWS_Infra`, `kbs`, `AgentsKBs`) | librería; kbsurfaces sirve sus stores | varios | 2026-10-05 |
| kgdb | capa hueca de re-exportación de sldb | 461 docs | 2026-09-20 |

**Actualización 2026-11-15** (inventario por `ast` en `/home/jp/proyectos/SLDB_1`, detalle en
`runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md`): la tabla de arriba es del
2026-10-09 y no lista a IR (specIR) ni a graph_ui como consumidores Python. Hoy los cinco del
workspace suman 527 sitios de import de sldb:

| consumidor | sitios de import | archivos | a módulos internos (`store`, `runtime`, `core`, `links`) | por `sldb.cli*` | último commit |
|---|---|---|---|---|---|
| deskops | 330 | 100 | 123 | 21 | 2026-11-15 |
| pron | 75 | 53 | 24 | 7 | 2026-11-06 |
| UIs/graph_ui | 56 | 19 | 13 | 5 | 2026-11-14 |
| IR (specIR) | 37 | 19 | 0 | 0 | 2026-11-15 |
| spec2viz | 29 | 9 | 0 | 0 | 2026-11-06 |

Lo más referenciado es `extract_model_data` y `render_model_markdown` de
`sldb.runtime.validation` (75 referencias entre deskops, pron y graph_ui), que sldb no declara
públicos. Ese inventario es el insumo de `RS2`.

Casi todos entran por dentro (`sldb.cli.*`, `sldb.store.io`, `sldb.runtime.validation`), no
por `sldb.api`. Casi todos los stores de 17 modelos son desks de deskops, incluido el de kimun.

| UI | tecnología | canal |
|---|---|---|
| graph_ui `frontends/mindmap` (activa) | React + React Flow por CDN, server Python | librería (local) o HTTP a `sldb serve` (remoto) |
| graph_ui `apps/knowledge-workbench` | React 18 + Vite 5 | HTTP |
| graph_ui `apps/review-workbench` (histórica) | React + xyflow + Vite | HTTP |
| sldb `surface/` | React 18 + Vite 7 + ProseMirror (editor) | HTTP |
| sldb-ui | Astro 7 + React 19 + Bun | CLI `python -m sldb … --format json` |
| kbsurfaces | lanzador de las tres por store (puertos 8800/8810/8820) | CLI + HTTP + lee `.sldb/` |

`kimun serve` usa el mismo puerto (8787) y casi las mismas rutas: las UIs por HTTP son lo más
barato de mover; deskops es lo que más stores mueve.

## 3. wittgenstein: motor de G (no almacén)

La capa G (hechos, contextos, verdad y sentido) es un **paquete aparte de kimun sobre la base**
(decisión 43, `14 §19`); wittgenstein es su **productor y evaluador**, no su almacén (`14 §11`).

`/home/jp/proyectos/wittgenstein` (Python): texto → contextos y signos locales con offsets →
declaraciones `(R a b) @ctx` → un WiGame por (contexto, relación) con matriz de verdad V_i y de
sentido S_i (Sinn/Sinnlos/Unsinnig) → reglas `(if …)` y deducción (I*) → convergencia entre
contextos (identidad propuesta por implicación entre configuraciones, nunca por string) →
curaduría. Cada hecho lleva evidencia
`{prov:[{document_id, span, extractor, confidence}], tier, curation, derived_from, history}`.
Runtime de S-expressions. Diseño que manda: `matrix-shrdlu-spec/specs/convergence.md`.

| wittgenstein | kimun |
|---|---|
| `Prov{document_id, span}` | arista con evidencia hacia `:sign/:span` |
| contexto | `:fact/:context` |
| declaración / `Fact.proposition` | `:fact/:triple` |
| regla `(if …)` | `:symbol/:proposition` |
| promote/reject con historia | sucesión con actor |
| V_i, S_i, I, proyecciones | índices derivados, no nodos |

Desajustes: evidencia dentro del hecho (kimun la quiere en aristas); ids aleatorios (salvo
`tools/kb/store.py` y el legado `hashed_tractatus`, que ya hashean contenido); offsets en code
points sobre el documento entero vs grafemas por hoja; `:proposition` sin formas anidadas;
verdad y sentido sin lugar en el triple; símbolos atados al idioma (`she@Q7186`) y relaciones
en inglés.

Estado del repo: raíz sin commits, falta `MIGRATION.md`, no existe el layout del README, las
dos líneas del motor (`W1`: `matrix-shrdlu-spec`, `f13c67d`, capacidades `C01–C20`; `W2`:
`Matrix/Matrix`, `f016c75`, capacidades `C21–C28`) no están reconciliadas (sí comparten historia vía
`origin/main`, contra lo que dice el README); persistencia mínima (un YAML por WiGame).

El contrato completo de inclusión entre ambas líneas está fijado en
[`docs/v2/tests/wittgenstein-manifest.md`](tests/wittgenstein-manifest.md) (respaldo legible por
máquina en `test/fixtures/wittgenstein/manifest.edn`, 28 capacidades: `25 required`, `3 deferred`,
`5` exclusiones transversales `X01–X05`):

- **Línea `W1` (`C01–C20`):** extracción con offsets, símbolo contextual (`s = (w, c)`), descomposición
  offline (`:proposed`), `WiGame` por `(contexto, relación)`, `Li`/`Vi`/`Si`, álgebra relacional,
  fórmulas anidadas, deducción, runtime (`retract`/`why`/`ambiguity`/`define`), evidencia multi-cita,
  rutas de contexto, `CHIC`, convergencia/proyección dirigida, mantenimiento (`C_k`/`D_i`), métricas
  SIA tras protocolo externo, `ask` con `Si`, arnés corpus (`memcap`) y snapshot lógico (`C20`).
  Solo el diálogo REPL completo en prosa (`C18`) queda diferido; su contrato API/sesión pasa a
  `T13` y la vista mínima del circuito y de las señales sigue siendo requerida en *Operación y vista* (§1).
- **Línea `W2` (`C21–C28`):** axiomas de orden estricto y total (`C21`), enrutamiento por término medio
  objeto→sujeto (`C22`), `shape_guard` lógico (`C23`), ensamblado hipertensor/partición (`C24`,
  diferido como opt-in bajo `memcap` sin obligar matriz global `p×p` por decisión 26), esquemas de
  reglas con variables y grounding finito (`C25`), reflexión controlada `rel:`/`ctx:` (`C26`), emisión
  determinista desde instancia (`C27`) e importadores OWL/UNL/legacy (`C28`, diferidos hasta
  seleccionar consumidor).
- **Exclusiones deliberadas (`X01–X05`):** kernels globales legacy, causalidad experimental
  (`appendix_causality`), layout YAML ad-hoc e IDs aleatorios como autoridad, equivalencia textual de
  prosa REPL y defectos conocidos de `W1`/`W2` (`F06`, `F13`, `F14`, `F15`, `F16`, `F17`).

Pendiente de kimun: el adaptador que lee S/M de kimun y escribe hechos G con evidencia en
aristas, y el diseño de esa frontera (decisión 19, `05-estado.md §3`).

## 4. Ecosistema sldb v1

- **v1 sigue en v1** (decisión 18): los consumidores de la tabla de §2 no se migran por ahora
  y kimun no está desplegado, así que sus stores e historial se pueden regenerar. Detalle de
  la decisión: `05-estado.md §3`.
- **Pendiente en el repo de sldb v1** (su propia inbox): el store `.sldb` no se versiona; hay
  que sacar shards e índice de git (`f9047b5`).
- `~/.sldb` ya no es un inventario de decenas de stores enlazados.

FILE:instruccion
Cold-bundle de la tarea task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bin/kimun include check
- deskops graph missing --root .

