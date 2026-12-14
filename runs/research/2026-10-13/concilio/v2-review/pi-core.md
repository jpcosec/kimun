# pi — impacto técnico de docs/v2: core / store / identidad / parser

Solo lectura y análisis. No se ejecutaron suites ni comandos pesados; no se tocó producto.
Alcance: contraste de la dirección vigente (`README`, `00`, `01 §4`, `02`, `04`, `05`,
`07`, `10`, `11 §1`, `12 §1`, `13`, `14`, `drafts/`) contra `src/kimun/kernel`,
`src/kimun/host` y `src/kimun/surface/docs.cljc`. **No se asume resuelta D0 ni D-G**:
donde el estado depende de ellas se dan las dos ramas.

## 1. Estado actual vs objetivo, por eje

| eje | estado actual (código) | objetivo (docs) | brecha |
|---|---|---|---|
| Identidad de nodo | `id = H({:class :kind :content})`; `address` derivada del kind. `src/kimun/kernel/node.cljc` (`identity-form`, `node-id`, `address`); canon en `canon.cljc` | `14 §21`/decisión 46 (pendiente): id = lugar (estructural S / semántico M,G); hash = verificación de mutación. `01 §4` principio 3 declara `id = contenido` (bajo revisión) | estructural: cambia el id de **todo** nodo y lo que cuelga de él |
| Aristas | `id = H(identity-form)` sin timestamp; `:from`/`:to` son **hashes**; evidencia `:ref-hash`. `src/kimun/kernel/edge.cljc` | `14 §21`: enlaces por lugar/nombre, no por hash; `fuentes-identidad` F8/F10 | estructura de aristas y su indexación |
| Árboles | id ULID nominal; `H(descriptor)`, Merkle `H(tree-object)`. `src/kimun/kernel/tree.cljc` | `14 §20`: Merkle por **ruta** sobre lo trackeado; ID = lugar estructural | esquema de almacenamiento y reconciliación |
| Revisión | 8 campos; `trees/edges/incidence` = raíces mmap; `revision-id = H(8 campos)`; `tx-id = H(plan resuelto)`. `src/kimun/kernel/revision.cljc` (`apply-plan`) | `14 §18–§19`: registro por documento, plan fuera del CAS | formato de store nuevo |
| Store estable | formato 4: registro por documento (anchor + `:class` + `:cached?` + `merkle-root`/`:content-hash`) + árbol/bloques en caché `<store>/cache/`; índice mmap por ids internos; **plan del build sigue en el CAS** (`revision.cljc:789,796`); 3 aristas/doc redundantes (`surface/docs.cljc` `binding-ops`/`registry`) | `14 §19`: capa caché / store estable / grafo; `14 §20`: Merkle por ruta, plan a caché o eliminado, sin mmap-por-id ni las 3 aristas; `12 §1` K2a/K2b | núcleo del store a rehacer |
| Clases/instancias | `include` exige `:model` por regla (`surface/include.cljc` `parse`); docs sin modelo persisten su árbol entero (`docs ingest`, `md/ast->plan`); `:class` solo en descriptor de formato 4; `generic/<ext>` de `10 §11` no implementado | decisión 41 / `14 §18`: todo documento instancia de una clase; genérico = perfil por tipo de archivo (por store); herencia | K3 sin prerequisitos (perfil + clase inexistentes) |
| Parser M | `surface/markdown/{cst,cst_ast,ast,render,plan}` nativo; pod tree-sitter `host/treesitter.cljc` + `surface/models/blocks.cljc`; bandera `KIMUN_PARSER=treesitter` opt-in, ~3% divergencia en Markdown libre; `parser-version "1"` fijo (`host/store_cache.cljc`) | decisión 29 / `04 §11`: pod como parser de M por fases; fase 3 (rangos de bytes/ids del CST) pendiente; K6 = registrar contrato de parse como digest | S1/S2/K6 |
| Modelos | 1 descriptor EDN en árbol `models` hace extract y render (template v1). `surface/models/store.cljc` (`define-plan`, `models-tree`), `descriptor.cljc`, `extract.cljc`, `render.cljc` | decisión 42 / `14 §18.7`: modelos de **anclaje** y de **generación** separados; template = caso especial del selector; M1 = spec 16 | alcance de los modelos |
| Grafo | `surface/{graph,edges,semantic,links}` viven en el mismo repo/anillos que la base; no hay `kimun.graph.*` | decisión 43 / `14 §19.3`: el grafo es paquete aparte sobre la base (modelos, clases, G) | P1 |
| Capa G | no implementada; `:symbol/:fact` resuelven por existir en el CAS; `:fact/:triple {:context}` = id del nodo contexto; decisión 24/31 EN REVISIÓN | `12 §3` + `drafts/capa-g-dudas.md`: wittgenstein productor/evaluador; sentido (`sinnvoll/sinnlos/unsinnig`) × verdad (anclado/derivado) | D-G abierta |
| Include | `kimun.include.edn` v1; en este repo vacío (sin modelos ni documentos, `13 §3`) | `13`: globs, `:git :ignore|:track`, `:force`, `:exclude` | K8 (nombres por ruta), K3 (docs sin modelo) |

## 2. Cambios concretos por etapas (respetando dependencias de `12 §1`)

**Etapa 0 — decisiones (sin código).**
- **D0** (identidad): opción (a) IDs taxonómicos puros, ningún CAS como identidad; opción (b)
  CAS para contenido + capa de identidades (ocurrencias S, símbolos M contextuales, hechos G en
  contexto con IDs propios; propuesta P2 de codex). Sin D0 no se toca K1, K2b, S2, G1.
- **D-G** (ejes): verdad = anclado/derivado vs valor operacional TRUE/FALSE/UNKNOWN. Sin D-G no
  se redacta el spec de G. `drafts/capa-g-dudas.md` deja decisiones 24 y 31 en revisión.

**Etapa store-base (paralelizable hoy, salvo lo que toca identidad).**
- **K2a**: Merkle por ruta sobre lo trackeado + plan del build fuera del CAS. Toca
  `revision.cljc` (`head-views`, `apply-plan` `:new-objects`, `tx-id`), `store.cljc`
  (`heads-record`, `open-from-heads`), `mmap.cljc` (esquema de claves), `surface/docs.cljc`
  (`registry`/`cache-write!`), `host/fs_store.cljc`. Coordinar con **K8** (nombres por ruta).
- **K6**: digest del contrato de parse/selector en la caché. Toca `host/store_cache.cljc`
  (`parser-version`, `cache-key`), `surface/docs.cljc` (`doc-tree` `:stale?`), y
  `surface/diagnostics.cljc` (distingue `source-changed`/`contract-changed`/`parser-unavailable`).
- **K8**: nombres cualificados por ruta; el nombre corto como alias. Toca
  `surface/include.cljc` (`file-stem`, `plan`, colisión por stem) y el `:name` del descriptor.
- **K4/K5** (tras K2a): packfiles (`runs/research/2026-10-08/A4-packfiles.patch`) e índice de
  nombres/GC.

**Etapa identidad (solo tras D0).**
- **K1**: ids por lugar; hash como atributo de verificación; borrado de un ID estructural se
  **declara** (transparencia). Reescribe `kernel/node.cljc`, `kernel/edge.cljc`,
  `kernel/anchor.cljc` (estados por lugar, no por hash), `kernel/reconcile.cljc`,
  `kernel/mmap.cljc` (claves), `store.cljc` (`reachable`/`verify`: hoy es un cierre acíclico
  por hash, dejaría de serlo), `tree.cljc` (ID por ruta vs ULID) y `bb oracle`/`scripts/canon_oracle.py`.
- **K2b**: sin índice mmap por ids internos ni las 3 aristas/doc. Depende de K1+K2a.
- **S2**: anclas por rangos de bytes / ids de nodo del CST (depende de K1).

**Etapa parser (S1, hoy).**
- **S1**: cerrar el ~3% de divergencia del CST en Markdown libre; decidir default
  (`KIMUN_PARSER`); fase 2 (`cst-ast.cljc`) y fase 3 (`R2-report.md §5`). Con K6 antes de
  cambiar el default.

**Etapa clases/modelos (M1 → M2 → K3).**
- **M1** (spec 16): modelos de anclaje/generación, selector EDN sobre tree-sitter, herencia de
  clases. Implementación depende de P1 y K1.
- **K3**: registrar docs sin modelo con la clase genérica del perfil. Requiere el perfil **por
  store** en `store.edn` (`14 §18.5`), la clase `generic/<ext>` y un `:class` en el descriptor
  (hoy solo lo escribe el camino cache format 4). Depende de M1 y de S1 estable.
- **M2**: regenerar los modelos del desk (`kimun.include.edn` vuelve a declarar `:models` y
  `:documents`).

**Etapa grafo (P1) y G (G1→G2/G3).**
- **P1**: extraer `kimun.graph.*` (modelos, aristas semánticas, grafo, G) con regla de anillo en
  `bb lint`; antes hay que partir `surface/docs.cljc` (base: archivos/anchor/cache-resolver;
  grafo: documentos tipados/modelos).
- **G1** (tras D0, D-G, M1, T01): reescribir spec de G sobre sentido × verdad; **G2** Datalog
  (Datalevin pod + respaldo in-process); **G3** embeddings (decisión 38).

## 3. Rutas y funciones actuales relevantes

- Identidad/canon: `kernel/node.cljc` (`identity-form`, `node-id`, `address`, `validate`);
  `kernel/canon.cljc`; `scripts/canon_oracle.py`.
- Aristas: `kernel/edge.cljc` (`types`, `required-evidence`, `identity-form`, `edge-id`).
- Árboles/Merkle: `kernel/tree.cljc` (`ulid?`, `create`, `descriptor-id`, `tree-object`,
  `commit`, `merkle-root`, `from-objects`).
- Revisión/esqueleto: `kernel/revision.cljc` (`apply-plan`, `check-base`, `incidence-value`,
  `head-views`, `register-tree-op`, `re-anchor`, `lazy-store`); `kernel/plan.cljc`
  (`ops`, `:register-tree`, `compose-plans`, capabilities, checks); `kernel/heads.cljc`;
  `kernel/mmap.cljc` (`path`, `leaf-capacity`, `nibbles-per-level`).
- Store/casos: `kernel/store.cljc` (`format-version`, `open`/`open-from-heads` sin replay en
  ≥2, `references` con kind derivado `[:tree-hash descriptor]`, `reachable`, `verify`,
  `verify-full`, `log-tail`); `host/fs_store.cljc` (`commit-tx!` bajo lock); `host/store_cache.cljc`
  (`cache-key`, `parser-version`); `host/lazy.cljc` (LazyMaps).
- Superficie documental: `surface/docs.cljc` (`doc-tree`, `cached-tree?`, `cache-write!`,
  `registry`/`registry-ops`, `binding-ops`, `track-plan`/`create-plan`/`update-plan`/`untrack-plan`,
  `source-of`, `payload-of`, `sync-report`); `surface/markdown/plan.cljc`
  (`ast->plan`, `ast->tree`, `ast->update-plan`, `store->ast`, `store->markdown`);
  `surface/markdown/{cst,cst_ast,ast,render,inline}.cljc`.
- Modelos: `surface/models/{store,descriptor,extract,render,segments,blocks,noise}.cljc`
  (`models-tree`, `define-plan`, blob `edn/model`).
- Include: `surface/include.cljc` (`parse`, `plan`, `diff`, `glob->regex`); `cli/commands/include.cljc`
  (`build-plan!`, `managed-block`).
- CLI/store: `cli/store.cljc` (`resolve-store`, `open!`, `:read-file`, `:store-dir`, `:content`);
  `cli/errors.cljc` (códigos).

## 4. Dependencias (de `12 §1`, sin cambiar prioridades)

```
D0 ──► K1 ──┬─► K2b
D-G ─┐      └─► S2
K8 ──► K2a ─┬─► K4
            ├─► K5
            └─► G3
M1 ──► M2, K3
S1 (estable) ──► K3, K6
P1 ──► M1 (implementación), C2
G1 (D0,D-G,M1,T01) ──► G2, G3, K7
```
Invariantes que ningún cambio puede romper (`12 §1`): `bb lint`, `bb test` verdes, paridad v1
sin brechas, `include check` limpio, `bb oracle` (solo cambia dentro de K1, a propósito).

## 5. Riesgos de migración / compatibilidad

- **Bump de formato inevitable.** K1/K2a/K2b cambian ids de nodo/arista/árbol y, por `:base` en
  el plan resuelto, `tx-id`/`revision-id`. Hoy `stores upgrade` cubre 1→2, 2→3, 3→4
  (`cli/commands/stores.cljc` `upgrade-store`); haría falta 4→5 o confiar en
  `include build --rebuild` (decisión 18: kimun no desplegado ⇒ los stores se regeneran). Hay
  que declarar la política explícitamente.
- **`open`/`verify` asumen id = hash.** `store.cljc` `reachable` cierra por referencias
  hash (acíclico por construcción) y `verify` rehashea por id. Con ids por lugar hay que
  sustituir el cierre por un índice de rutas y resolver la **transparencia** al borrar un ID
  estructural (`14 §21`, respuesta del dueño).
- **`mmap` e `:incidence` indexan por id.** `incidence` (clave node-id → aristas) y el
  `:trees` mmap (tree-id → [descriptor merkle]) son el mecanismo de reconciliación actual;
  `14 §20` los reemplaza por un Merkle por ruta. Cambia `apply-plan`, `check-base`/`diff` y
  `head-views`.
- **Caché sin contrato de parse.** `host/store_cache.cljc` `parser-version = "1"` fijo: activar
  tree-sitter sin K6 daría falsos `:stale?` y `:edited` (`surface/diagnostics.cljc`). Debe ir K6
  antes que S1.
- **Autoridad archivo vs commit (F25 / C1).** En `cli/commands/fields.cljc` (`mutation`) y
  `cli/commands/docs.cljc` (`create`/`update-typed`) se hace `store/commit!` y **después**
  `spit`; un fallo de escritura deja revisión confirmada con fingerprint inexistente. Choca con
  `00 §6.1`/`14 §2` (el archivo es la autoridad de S). Cualquier rediseño de "source" debe
  fijar la atomicidad antes de confiar en escrituras.
- **Integridad de la caché format 4.** `verify` no exige los tree objects derivados
  (`store.cljc` `references`/`reachable`); la raíz solo se verifica al leer vía el resolver. Es
  coherente con `14 §19` (caché recomputable) pero deja la comprobación como responsabilidad de
  la superficie.
- **`surface/docs.cljc` es cuello de botella.** Mezcla base (archivos/anchor/resolver de caché)
  y grafo (documentos tipados/modelos): P1, K2a y K3 lo tocan a la vez (`12 §1` ya pide coordinar).
- **Include v1 exige `:model`.** `surface/include.cljc` `parse` rechaza reglas sin `:model`, así
  que K3 (docs sin modelo) requiere cambiar el formato de include o introducir la clase genérica.
- **`bb oracle` fija 9 ids canónicos.** K1 puede cambiarlos a propósito (`12 §1`); el oráculo
  debe actualizarse junto con el contrato, no antes.
- **Pods/release.** S1 por pod tree-sitter no se construye en CI y los `sha256` de pods están
  `nil` (`release.edn`); un cambio que active el pod por defecto debe fijar el pin (no es de este
  eje, pero condiciona K6/S1).

## 6. Dudas que requieren decisión (no resueltas aquí)

1. **D0**: opción (a) IDs taxonómicos puros vs (b) CAS de contenido + capa de identidades
   (P2). Define el alcance de K1/K2b/S2 y si sigue habiendo CAS como identidad.
2. **Alcance de `14 §21`**: ¿se adopta para todo el kernel o por capas? `14 §21` "PENDIENTE DE
   CONFIRMAR ALCANCE"; revisa `01 §4` principio 3 y decisiones 1, 3 y 4.
3. **D-G**: verdad = anclado/derivado vs valor operacional TRUE/FALSE/UNKNOWN (bloquea G1).
4. **Escritura de IDs** (p. ej. `src:… › section:… › para:2`, `ctx:kb › ctx:cocina › hoja`):
   sintaxis y resolución; preguntas abiertas en `drafts/ids-desde-matrix.md` (¿el ID estructural
   sobrevive a un renombre/movimiento? ¿dónde nace un símbolo nuevo?).
5. **`:sign/:external` y §6.2**: ¿se coloca el ancla de archivo en el árbol, se especializa la
   regla de resolución o cambia el contrato? (interactúa con F2 de `pi-bugs.md` y con K2a/K2b).
6. **Frontera de proceso de G**: wittgenstein (Python, protocolo) vs reimplementación in-process
   en `kimun.graph` (12 §3 vs spike R1); define el alcance de G1.
7. **Perfil y clase genérica** (`14 §18.1/§18.5`): dónde se declara el perfil por store y qué es
   `generic/<ext>`; prerequisito de K3 y del include v1.
8. **Política de migración** de stores existentes: regenerar (`include build --rebuild`, decisión 18)
   vs conservar y añadir un paso de upgrade de formato.
9. **Atomicidad de la autoridad de S** (F25/C1): ¿before-image + rename atómico con el commit, o
   aceptar revisión adelantada al disco? Es decisión de contrato, no solo de implementación.

## 7. Fuentes revisadas

`AGENTS.md`; `docs/v2/README.md`, `00-nucleo.md`, `01-orden-filosofico.md` (§4),
`02-sustrato-computacional.md` (§1–§6.5), `04-superficie-markdown.md`,
`05-estado.md`, `07-modelos-como-nodos.md` (cabecera), `10-escala.md`,
`11-adaptadores.md` (§1–§2), `12-ecosistema-y-pendientes.md` (§1–§3), `13-include.md`,
`14-juego-del-lenguaje.md`; `drafts/{sesion-2026-10-08-09,preguntas-abiertas,fuentes-identidad,capa-g-dudas,ids-desde-matrix}.md`;
código: `kernel/{node,edge,canon,tree,revision,plan,heads,mmap,store,anchor,reconcile,upgrade}.cljc`,
`host/{fs_store,store_cache,lazy}.cljc`, `surface/docs.cljc`,
`surface/markdown/{plan,cst,cst_ast,ast,render,inline}.cljc`,
`surface/models/{store,descriptor,extract,render,segments,blocks}.cljc`,
`surface/include.cljc`, `cli/store.cljc`, `cli/errors.cljc`,
`cli/commands/{docs,fields,stores,include}.cljc`.
Informes de pares leídos: `concilio/{pi-bugs,claude-madurez,agy-pendientes}.md` y
`runs/research/2026-10-13/diagnostico.md`.
