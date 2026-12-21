---
estado: vigente
posee: contrato de superficie para consumidores (RS2)
fuentes: [bases/cli/, bases/http/, bases/mcp/, python/]
al: 2026-12-21
---

# Superficie de kimun para sus consumidores (contrato RS2)

Contrato de superficie de kimun para quien hoy importa sldb en proceso: qué operación de sldb
tiene equivalente en kimun, en qué superficie (CLI, HTTP, MCP, paquete montado, envoltorio
Python), con qué garantía y qué **no** se garantiza. Se escribe contra el uso real inventariado
en `runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md` (527 sitios de import:
deskops 330, pron 75, graph_ui 56, IR 37, spec2viz 29), no contra la API interna de sldb.

Fila `RS2` de `12-ecosistema-y-pendientes.md`; `RS1` (leer el sldb de hoy, sin reemplazarlo) está
en `kimun.ops.interface.ingest` (`stores ingest --from-v1`). Cada mapeo cita el código de este repo; los
códigos de salida y el envelope son de `06 §1` y siguen valiendo tal cual.

## 0. Regla de anillo para el consumidor

Un consumidor **no** entra por sldb ni por el núcleo de kimun: entra por una superficie.

| Cómo entra el consumidor | Qué puede usar | Regla |
|---|---|---|
| Paquete de Anillo 3/4 montado en kimun (`kimun.lock.edn`) | relaciones y proyecciones declaradas sobre Anillo 1, `(reading …)`, `(def-projection …)`, vistas | sólo depende hacia anillos menores; lo hace cumplir `pkg check` (`bases/cli/src/kimun/cli/commands/pkg.cljc`) y la monotonía de `:ring` (`components/pkg/src/kimun/pkg/resolver.cljc`) |
| Fuera de kimun (envoltorio Python, otro lenguaje) | CLI `kimun …` por subprocess, `serve` HTTP, MCP | el núcleo **nunca** depende del consumidor; nada de kimun importa `sldb`, `deskops`, `pron`, `spec2viz` ni `graph_ui` |

Lo que esta regla prohíbe, explícitamente: un paquete de Anillo 1/2 no puede hacer I/O ni depender
de una cara; un consumidor no puede importar la implementación interna de un brick
(`components/<nombre>/src/kimun/<nombre>/**`, sin su `interface.*`) ni leer `.kimun/` a mano sin
pasar por una superficie (ver §5).

## 1. deskops (330 sitios: 181 no-test, 149 test)

| Uso inventariado en sldb | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `stores check --store .sldb --format json` leído como `models[].documents[].{path,name,note}`, `errors[].{code,subject,document,what}` (`inventario §5`) | `kimun pkg check` (paquetes) + `kimun doctor` (hallazgos del desk) + `kimun include check` (deriva git) — **no** hay un `stores check` con esa forma de `:data` | CLI | alpha (forma de `:data` distinta; ver §5) |
| `extract_model_data`, `render_model_markdown`, `validate_model_input_roundtrip` (75 refs, `inventario §2.1`) | `kimun extract`, `kimun render`, `kimun validate` (`bases/cli/src/kimun/cli/commands/direct.cljc`; núcleo en `components/runtime/src/kimun/runtime/models.cljc`) | CLI | estable |
| `doc_status`, `track_document_file`, `untrack_document`, `documents_hash`, transacciones de documento (fachada, `inventario §2.3`) | `kimun stores ingest --from-v1 PATH` lee el store v1 **sin trackearlo** (`components/ops/src/kimun/ops/ingest.cljc`, CLI en `bases/cli/src/kimun/cli/commands/stores.cljc`) | CLI (lectura) | alpha (sólo lectura; no hay escritura a v1, por diseño) |
| lecturas crudas de `.sldb/core/*.yaml`, `store_index.yaml`, mtime como firma (`inventario §6`) | `kimun stores ingest --from-v1` devuelve `{:documents :lost :summary}` con `path`/`hashes` por documento; el motivo de cada pérdida está en `:lost` con vocabulario cerrado | CLI | alpha |
| `load_runtime_documents`, `find_structural`, `where_matches`, `DocumentFilter` (`inventario §2.1`, pron y graph_ui también) | `kimun declare read` (proposiciones del proyecto), `kimun sparql`, `kimun view` | CLI | alpha |
| `bootstrap.py` invoca el CLI sólo si sldb no se puede importar: `models add`, `stores update`, `models list --format json` (`inventario §5`) | `models list` **sí** contesta (`{count, models}`, exit 0); `models add` y `stores update` no existen (exit 6), y la superficie de kimun es declarativa (`declare`), no un espejo | — | **ninguna (gap)** |
| `stores sense|health|changed|seen` vía CLI y `GET /stores/*` (`inventario §5`) | `kimun stores sense|health|changed|seen` (`bases/cli/src/kimun/cli/commands/stores.cljc`, grupos en `bases/cli/src/kimun/cli/main.cljc`) y `GET /stores/sense`, `GET /stores/health` (`bases/http/src/kimun/http/routes.cljc`) | CLI + HTTP | sense/changed estable; health alpha |
| reglas: `rules check --format json` leído como `findings[].code` (`inventario §5`) | `kimun doctor --only` (hallazgos) y `(rules-check)`/hooks declarativos; no hay `rules check` con `findings[]` | CLI | alpha |
| lectura/escritura de `.sldb/runtime/graphs/*.kg.json` (`inventario §6`) | **hay grupo `graph` desde el 2026-12-13**, y `kimun graph export [-o FILE]` da el node-link portable (`{"directed" "multigraph" "graph" "nodes" "links"}`) que consume una UI;: `kimun graph data [--relation R] [--kind K] [--limit N]` y `kimun graph cycles` sobre las proposiciones (`bases/cli/src/kimun/cli/commands/graph.cljc`), el mismo `{:nodes :edges :stats}` de `GET /api/graph`; `.kg.json` sigue sin lector. Más cerca: `kimun view export` para diagramas (Anillo 3) y `kimun stores ingest --from-v1` para leer el `.sldb`; `.kg.json` no tiene formato ni lector | — | **ninguna (gap)** |

## 2. pron (75 sitios: 65 no-test)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `resolve_model_ref`, `describe_model`, `describe_model_fields`, `load_registered_model`, `is_model_registered` | modelos como descriptores EDN; `kimun fields`, `kimun models` | CLI | alpha |
| `add_model`, `add_model_field`, `remove_model_field`, `edit_model_template`, `promote_model_draft`, `validate_model_draft` | `add_model_field` → `kimun models add-field NAME TERM --key K --placement P [--title T]`, `remove_model_field` → `kimun models remove-field NAME TERM` (2026-12-14, `bases/cli/src/kimun/cli/commands/models.cljc`; MCP `kimun_models_add_field` / `kimun_models_remove_field`): editan el mapa `:fields` del `(def-projection …)` y **se revierten** si el proyecto deja de leer o si una forma se queda sin quién lea un campo que exige. `validate_model_draft` → `kimun models check [NAME]` y `kimun extract`/`render`/`validate`. **Falta** crear un modelo desde cero (`add_model`), editar la plantilla (`edit_model_template`) y promover un borrador (`promote_model_draft`): la forma SHACL del modelo sigue escribiéndose a mano | CLI + MCP | parcial |
| `Corpus`, `CorpusEntry`, `Hit`, `Matcher`, `cosine`, `DocumentIndex`, `Embedder` (`sldb.api.corpus/matching`, `inventario §2.2`) | **búsqueda por texto desde el 2026-12-13:** `kimun graph find TEXT [--kind K] [--limit N]` (`bases/cli/src/kimun/cli/commands/graph.cljc`) devuelve los nodos cuyo id o etiqueta contiene TEXT, sin distinguir mayúsculas y con el mejor casamiento primero (etiqueta exacta, prefijo, id exacto); `GET /api/graph/find?q=` y MCP `kimun_graph_find` dan lo mismo. Para el vocabulario del proyecto siguen `kimun declare terms` / `about` / `members`, y `kimun sparql` para consultar por predicado. **Falta** el matcher difuso, el puntaje (`cosine`) y los embeddings: no hay `Corpus`/`DocumentIndex` | CLI + HTTP + MCP | parcial |
| `children`, `descendants`, `neighbors_via`, `parent`, `roots`, `sources`, `targets` sobre `GraphSnapshot` | `kimun graph node ID` (`:out`/`:in`), `graph edges-from|edges-to NODE` (`sources`/`targets`), `graph neighbors NODE [--relation R]` (`neighbors_via`), `graph descendants NODE --relation R` (`children`/`descendants`, cierre transitivo, un ciclo se anda una vez) (`bases/cli/src/kimun/cli/commands/graph.cljc`); `graph parent NODE --relation R` cubre `parent`, `graph roots --relation R` cubre `roots`, y `graph path FROM TO [--relation R] [--directed]`, `graph order [--relation R]`, `graph components [--relation R]` y `graph similar ID [--relation R] [--limit N]` cubren path/order/components/similar (cimas de la relación). Vecindad y cierre también por `kimun sparql` con property paths (`rdfs:subClassOf+`, `skos:broader*`) y `kimun view`/`view export` para verlo; no hay `GraphSnapshot` propio ni sus verbos | CLI | **ninguna (gap)** |
| `deep_get`, `deep_set`, `deep_delete`, `WherePredicateError` | `kimun fields`, `kimun sparql`; los errores son `:declare/*`/`:query/*` | CLI | alpha |
| `edges_from`, `edges_to`, `rebuild_edges`, `check_edges`, `load_edge_index` | `edges_from`/`edges_to` son `kimun graph edges-from NODE` y `graph edges-to NODE` (2026-12-13, `bases/cli/src/kimun/cli/commands/graph.cljc`); `rebuild_edges`/`check_edges`/`load_edge_index` siguen sin equivalente, porque no hay índice de aristas persistido que reconstruir (el grafo se deriva de las declaraciones). Tampoco hay `kimun include build` (`bin/kimun include build` → `cli/usage`, exit 6; `include` sólo tiene `check`, `gitignore`, `hook`, `bases/cli/src/kimun/cli/commands/include.cljc`). Las proposiciones viven en el grafo evaluado, no en un índice de aristas que se reconstruya | — | **ninguna (gap)** |
| `store.yaml` commiteado con `version/links/models/predicates/generate/derived/include/graph_backend/policy` (`inventario §6`) | `.sldb/store.yaml` se **lee** (`stores ingest --from-v1`); el include propio de kimun es `kimun.include.edn` (`docs/v2/13`) | CLI | alpha |

## 3. graph_ui (56 sitios: 36 no-test)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `python -m sldb serve` + `GET /views/<name>` con ETag, `GET /health` (`inventario §5`) | `kimun serve` (`bases/cli/src/kimun/cli/main.cljc`), `GET /health` (`bases/http/src/kimun/http/routes.cljc`), `GET /schema`, `GET /graph`, `GET /ast`, `GET /fields`, `GET /extract`, `GET /render` (`:274-281`), `POST /save`, `POST /db/query` (`:278,286`) | HTTP | alpha (no hay `/views/<name>` ni ETag) |
| `load_runtime_documents`, `resolve_indexed_document`, `indexed_model_bases`, `AmbiguousDocument` | no aplica ya: el store y su índice se retiraron el 2026-12-02 (`05-estado.md`), así que un documento es su archivo y no hay índice que resolver ni nombre corto que pueda ser ambiguo; las lecturas son `kimun declare read` (proposiciones del proyecto) y `kimun fields` sobre una ruta | CLI | no aplica |
| `build_document_ir_json` | `GET /ast` y `kimun eval '(ast …)'`; `kimun view export` para diagramas | HTTP + CLI | alpha |
| `parse_links`, `split_anchor`, `extract_section` (`sldb.links`) | `kimun declare anchors`, `kimun fields` | CLI | alpha |
| escritura de `.sldb/runtime/mindmap-view.json` (`inventario §6`) | `kimun view export --out`; el archivo es del consumidor | CLI | ninguna (gap) |
| `GET /plugins`, `GET /types/check`, `GET /db/summary` (`repl_plugins_test`) | existen en kimun (`bases/http/src/kimun/http/routes.cljc`) | HTTP | alpha |

## 4. specIR / spec2viz (37 + 29 sitios)

| Uso inventariado | Equivalente en kimun | Superficie | Estabilidad |
|---|---|---|---|
| `sldb.api.notations`: `load_spec`, `validate_spec`, `resolve_view`, `evaluate_projection_view`, `node_id`, `SpecSync` (`inventario §2.2`) | `kimun view` y `kimun view export --notation` (`bases/cli/src/kimun/cli/main.cljc`), notaciones en `components/notation/src/kimun/notation/` | CLI | alpha |
| `sldb.mcp.{changes,paging,registry,write}`: `ReadTools`/`WriteTools`, `PROPOSES`/`READ_ONLY`/`WRITES` (`inventario §2.2`) | `kimun mcp` (`bases/cli/src/kimun/cli/main.cljc`), herramientas `kimun_*` con `:read-only` explícito (`bases/mcp/src/kimun/mcp/mcp.cljc`) | MCP | alpha (nombres y conjunto de herramientas no son los de sldb) |
| `python -m sldb mcp --extension specir.mcp_extension:register` (`inventario §5`) | `kimun mcp --extension 'CMD ARGS'`: CMD es un servidor MCP por stdio cuyas herramientas se montan junto a las de kimun (`bases/mcp/src/kimun/mcp/extension.cljc`, 2026-12-15) | MCP | alpha |
| `import sldb.api as api` + `create_document`, `save_document_payload`, `load_runtime_documents` (29 sitios, `inventario §2`) | `kimun extract`/`render`/`validate` y `kimun declare generate` (documentos generados desde proposiciones) | CLI | alpha |
| `sldb.models.notation.diagram_specs.*`, `BaseDiagram`, `DiagramType`, `DiagramStoreEnvelope` (`inventario §2.2`) | las notaciones de `lib/notation/` y `kimun view export`; el envoltorio de diagrama es de spec2viz | CLI | ninguna (gap: no hay clases de diagrama expuestas) |

## 5. El contrato común: envelope, códigos de salida, errores

Todo comando, ruta y herramienta MCP devuelve **un** envelope (`docs/v2/06 §1`,
`components/ops/src/kimun/ops/envelope.cljc`):

```clojure
{:ok true  :command "stores ingest" :data {…} :warnings []}
{:ok false :error {:type "pkg/check-failed" :message "…" :data {…}} :exit 1}
```

- **Exit codes** (`components/errors/src/kimun/errors/errors.cljc`, fachada `bases/cli/src/kimun/cli/errors.cljc`):
  0 ok · 1 `*/missing`, `*/empty` · 2 `*/ambiguous` · 3 rechazo · 4 `*/conflict`, `*/stale`,
  `:store/busy` · 5 store, `:route/*`, markdown, índice · 6 uso · 7 `:plan/rejected` con
  `{:check :capability}` · 70 cualquier otra cosa.
- **Errores son datos, nunca stacktraces**: `:type` es un keyword con namespace, el `:message`
  es el texto de la excepción tal cual (`ex-message`, `components/errors/src/kimun/errors/errors.cljc`) y `:data`
  es el ex-data reproductor sin `:type` (`cli-data`, `components/errors/src/kimun/errors/errors.cljc`); el
  envelope lo arma `components/ops/src/kimun/ops/envelope.cljc`.
- **`:lost` en vez de silencio**: lo que una lectura no mapea se informa con documento y motivo
  (vocabulario cerrado en `components/ops/src/kimun/ops/ingest.cljc`), y nunca aborta la lectura entera.
- Un consumidor no debe parsear texto humano ni contar líneas: lee `:ok`, `:data`, `:error.type`
  y `:exit`.

### El pod tree-sitter para quien vendoriza kimun (2026-12-14)

Markdown se lee solo con el pod (decisión 13), y un proyecto que **vendoriza** el código de kimun
(`bb vendor-update`) no trae ni el `lib/` de un bundle ni el build de desarrollo: sin pod, esas
lecturas mueren en `:markdown/parser-unavailable`. La vía soportada, parte de este contrato:

- **Un proyecto que vendoriza kimun ejecuta `kimun pod install` una vez (o fija `KIMUN_POD` a un pod
  propio).** `pod install [--version V]` baja el bundle de la release para esta plataforma,
  lo verifica contra el `SHA256SUMS` de la release y el pod contra el `MANIFEST.edn` del bundle, y
  deja solo `lib/pod-kimun-treesitter` en `~/.kimun/pods/<versión>/<plataforma>/`; a partir de ahí
  el lookup lo encuentra sin tocar el proyecto. Errores tipados: `:pod/usage` (6),
  `:pod/verify-failed` (3), `:pod/download-failed` / `:pod/unsupported-platform` (7).
- **`kimun pod path` dice qué pod se usaría y por qué**: `{:path :source :found? :version
  :platform :candidates [{:source :path :exists?}]}` para el orden `$KIMUN_POD` → caché de
  usuario → build de desarrollo del checkout → `lib/` del bundle (`08 §4`). Es la primera
  comprobación cuando una lectura dice `:markdown/parser-unavailable`: su `:data` ya trae
  `:looked` (cada lugar, con su `:exists?`) y el `:hint` de instalación.
- **Desde el `bb` del proyecto consumidor**, la misma instalación es una llamada:
  `(kimun.ports.interface.treesitter/install-pod! {:version "2.0.0-alpha.2"})` devuelve
  `{:path :version :platform :sha256 :asset}` y falla con los mismos tipos tipados — no hace
  falta que el proyecto reimplemente la descarga ni la verificación (ni, desde luego, un lector
  Markdown propio).

## 6. Envoltorio Python: `python/kimun` (implementado el 2026-12-13)

**Ya existe**: `python/kimun/` implementa esta tabla con la biblioteca estándar y sin importar
Clojure (`python/kimun/{cli,ingest,models,declare,graph,grep,packages,include,serve,history,edit}.py`, pruebas en
`python/tests/`; `kimun.cli.Envelope` es el mismo tipo que `KimunResult` y
`kimun.packages.list` es el nombre que esta tabla pide). Lo que sigue es la tabla de nombres,
derivada del uso real (`inventario §2.3`), agrupada por lo que el consumidor hace:

| Módulo/entrada | Nombres | Equivale a |
|---|---|---|
| `kimun.cli` | `run(argv) -> envelope`, `envelope_to_exit(envelope)`, `Envelope`, `KimunError`, `KimunResult` | `kimun …` por subprocess + el contrato de §5 |
| `kimun.ingest` | `ingest_v1(path) -> {documents, lost, summary}`, `Document`, `Lost` | `stores ingest --from-v1` |
| `kimun.models` | `extract(document, model)`, `render(payload, model=None)`, `validate(document=None, payload=None, model=None, mode=None)` | `kimun extract|render|validate` |
| `kimun.declare` | `read(project=None, declared_only=False)`, `add(form, to=…, context=…)`, `remove(form, to=…)`, `assert_(prop, by=…, reason=…, group=…, context=…, to=…)` (K5: `(assert! …)` por `eval`, persiste la aserción como declaración), `retract(id, by=…, reason=…, group=…)` (K5: `(retract! …)` por `eval`), `anchors(project=None, files=…)`, `terms(project=None)`, `about(term, project=None, exact=False, path=…)`, `members(pattern, project=None)`, `generate(project=None, check=False, paths=…)`, `preview(project=None, paths=…)` | grupo `declare` |
| `kimun.packages` | `check(project)`, `list(project, ring=None)`, `mount(lock_path)` | `pkg check`, `pkg list`, montaje por `kimun.lock.edn` |
| `kimun.include` | `check(project=None, staged=False)`, `plan(paths, project=None)` | `include check` |
| `kimun.history` | `list(project=None, group=…, actor=…, path=…, since=…)`, `show(id, project=None)`, `revert(target=None, project=None, group=…, actor=…, reason=…)` | grupo `history` (K1: procedencia y reversión de toda escritura) |
| `kimun.edit` | `edit_file(path, edits, expected_hash, actor=…, reason=…, group=…)` | `kimun edit FILE --edits EDN --expected-hash H` (K3: reemplazos exactos atómicos, hash obligatorio, actividad revertible) |
| `kimun.graph` | `data(project, relation=…)`, `cycles(project, relation=…)`, `node(id)`, `edges_from(id)`, `edges_to(id)`, `neighbors(id, relation=…)`, `descendants(id, relation=…)`, `parent(id, relation=…)`, `roots(project, relation=…)`, `find(text, kind=…)`, `export(project, output=…)`, `path(from, to, relation=…, directed=False)`, `order(project, relation=…)`, `components(project, relation=…)`, `similar(id, relation=…, limit=…)` | grupo `graph` (los quince subcomandos de `06`) |
| `kimun.grep` | `grep(pattern, glob=…, literal=False, ignore_case=False, context=None, limit=None)` -> `{matches, files-searched, truncated}` | `kimun grep PATTERN [--glob G]… [--literal] [--ignore-case] [--context N] [--limit N]` (regex salvo `literal`; git-ignored y binarios fuera; sólo lectura) |
| `kimun.serve` | `client(base_url, token=…)` con `health()`, `sense()`, `schema()`, `types()`, `documents()`, `graph(relation=…, kind=…, limit=…)`, `graph_node(id)`, `graph_edges_from(id)`, `graph_edges_to(id)`, `graph_neighbors(id, relation=…)`, `graph_descendants(id, relation)`, `graph_parent(id, relation)`, `graph_roots(relation)`, `graph_cycles(relation=…)`, `graph_export(relation=…)`, `graph_find(text, kind=…)`, `graph_path(from, to, relation=…, directed=…)`, `graph_order(relation=…)`, `graph_components(relation=…)`, `graph_similar(id, relation=…, limit=…)`, `ast(doc)`, `extract(doc, model=…)`, `render(doc, data)`, `eval_(sexpr, write=False)`, `query(…)`, `save(doc, payload=None)`, `apply_changes(changes)`, `catalog()`, `db_summary()`, `plugins()`, `models()`, `models_show(name)`, `models_check(name=…)`, `doctor(only=…)`, `lint()`, `detector_status()`, `fields(doc, path=…)`, `author_document(path)`, `types_check()`, `stores_health()`, `author_save(path, blocks=…|content=…)`, `author_declare(to, form, context=…)`, `author_edit(path, edits, expected_hash, …)` | `serve` HTTP (`routes.cljc:268-352`; las quince `/api/graph*`, las lecturas y las escrituras de autoría, incl. `edit-file!` de K3) |

Regla para ese envoltorio: **subprocess y envelope, no import de Clojure**; sin estado propio que
pueda divergir del desk; un solo lugar donde se traduce `:exit` a excepción de Python.

## 7. Lo que este contrato NO garantiza

- **Nombres internos.** Ni la implementación de un componente ni `kimun.ops.*` sin interfaz son superficie:
  cambian sin aviso. Lo único estable son los nombres de grupo/subcomando, las rutas HTTP, las
  herramientas MCP y los nombres de §6.
- **Forma exacta de `:data`.** Es estable por comando en lo que la tabla marca *estable*; en lo
  marcado *alpha* puede crecer, y crece con campos nuevos, nunca quitando los citados aquí.
- **Paridad con sldb.** No habrá `stores check` con la forma de sldb, ni `models add`, ni
  `edges rebuild`, ni `rules check`, ni `.kg.json`. (Las extensiones de proceso en `mcp` salieron
  de esta lista el 2026-12-15: existen, como servidores MCP montados por la base `mcp`.) Los
  gaps de las tablas son gaps decididos por el retiro del store (2026-12-02, `05-estado.md`), no
  deuda pendiente.
- **Escritura sobre un store v1.** `stores ingest --from-v1` es de sólo lectura; ningún consumidor
  puede esperar que kimun escriba en un `.sldb`.
- **`.kimun/`** como formato de datos del consumidor: no hay store propio que leer ni versionar.
- **El envoltorio Python** (§6) existe pero es **alpha**: cubre los nombres de esa tabla sobre
  el CLI y `serve`, y su forma puede crecer; el camino estable fuera de Clojure sigue siendo el
  CLI por subprocess con el envelope de §5.
- **`docs/v2/06 §3`** describe grupos retirados el 2026-12-02 (`docs`, `models`, `find`, `edges`,
  `graph`, `semantic`, `corpus`, `sections`, `predicates`, `rebuild-indexes`); la lista viva de
  grupos es `bases/cli/src/kimun/cli/main.cljc`. Este documento manda sobre 06 en cuanto a qué
  existe hoy.
