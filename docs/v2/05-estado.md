---
estado: vigente
posee: decisiones y estado narrado (lo verificable lo dan los gates: bb test, bb lint, bb arch, poly check)
fuentes: [bb test, bb lint, bb arch, poly check, git log]
al: 2026-12-21
---

# kimun (SLDB v2) — Estado (2026-10-09; nota al día 2026-12-15)

> **Nota 2026-12-15: ingesta de PDF como proyección derivada.** Diseño aprobado por el dueño:
> nada de texto plano como fuente ni tree-sitter sobre el PDF. Nuevo componente `pdf` y pod
> extractor (`adapters/pdf/kimun_pdf_extract.py`: PyMuPDF si está instalado, si no poppler
> `pdftotext -bbox`) que devuelve bloques con página y bounding box; `kimun pdf blocks FILE`
> extrae sin escribir y `kimun pdf ingest FILE [--dir DIR]` escribe `<name>.pdf.md` por el
> funnel de actividades (K1, revertible). El PDF sigue siendo la autoridad fuera de kimun y la
> proyección es regenerable, con el sha256 de la fuente en su cabecera. El localizador de ancla
> por página (`:pdf-page`, `02`) queda pendiente para el registro de lenguajes.

> **Nota 2026-12-16 (Plannotator, segunda ronda):** el evaluador anclado se rediseña sobre lo
> que existe (tarea); G1 va al drawer; embeddings opcionales en la búsqueda (tarea; los hits ya
> dicen `:ranker`); Node descartado; RS1 no se hace como ingesta: hay que copiar la funcionalidad
> de SLDB_1, y lo desbloquea definir qué es un plugin. Filas obsoletas de `12 §1` cerradas.
> Detalle: `drafts/preguntas-abiertas.md` («Cerradas el 2026-12-16»).
>
> **Nota 2026-12-16:** `v2.0.0-alpha.3` publicada (cinco bundles con sus pods + `SHA256SUMS`;
> publicación aprobada con el «dale nomas» del dueño). SERVE-4 cerrada: `serve` acepta cuerpos de
> hasta 2 MiB por defecto, `--max-body BYTES` lo cambia. `isa` es builtin en las declaraciones.
>
> **Nota 2026-12-15 (Plannotator, respuestas del dueño):** criterio común: usar las ontologías
> estándar ya enviadas (`resources/kimun/vocab/`) en vez de vocabulario propio. (1) Capa G: el
> valor TRUE/FALSE/UNKNOWN es un `sh:ValidationReport` calculado por contexto (TRUE =
> `sh:conforms`, FALSE = `sh:Violation`, UNKNOWN = ninguna forma lo cubre); diferido a G1.
> (2) Decisiones 24/31/35 reescritas: 24 → PROV-O (`wasAttributedTo`, `wasGeneratedBy`,
> `wasInvalidatedBy`); 31 → `oa:Annotation` con `oa:motivatedBy`; 35 → `odrl:Policy`/`Permission`.
> Ya aplicado: las propuestas de corrección de `propagate` son `oa:Annotation` + `oa:editing`.
> (3) SERVE-4 diferido hasta presentar detalle. (4) Extensiones de proceso en MCP aceptadas, en
> la base `mcp` de Polylith. Detalle: `drafts/preguntas-abiertas.md` («Cerradas el 2026-12-15»).
>
> **Nota 2026-12-14: Polylith real y lo que pidió legos.** (1) **Polylith** (aprobado por el dueño:
> «podemos agregarlo»; JVM solo para estructurar): `src/` ya no existe. El código vive en
> `components/` (cada uno con su `brick.edn` y su `kimun.<componente>.interface.*`), `bases/` (`cli`,
> `http`, `mcp`) y `projects/kimun` (el bundle); fuera de su componente solo se requiere la
> interfaz. `poly check` (JDK y `poly` en espacio de usuario, solo para chequear estructura) y los gates de
> Babashka (`bb lint`, `bb test`, `bb oracle`) mandan; detalle en `19-polylith.md` y la conversión en
> `runs/subagents/2026-12-14-polylith-p{1,2,3,4}/`. La vista anterior (`ed1f1e61`, que llamaba
> «bricks» a los paquetes de datos) se revirtió. (2) **Pedidos de legos** («legos no implementa nada
> encima de kimun»; sus ids K1–K5 no son los `K1…` de `12 §1`): procedencia y revert de toda escritura
> (`kimun.ops.interface.activity`, log en `refs/kimun/activities`, `revert!` LIFO por id, lista o
> `:group`, `kimun history`); `grep` del SDK (`kimun grep`); `edit-file!` con `:expected-hash` y
> matchers de respaldo (`kimun edit`); el pod para proyectos que vendorizan kimun (`kimun pod
> install|path`, orden `KIMUN_POD` → `~/.kimun/pods/` → checkout → bundle); y `assert!`/`retract!`, que
> persisten lo afirmado como declaración. Además `project-sources` y `close` del motor semántico
> pasaron a interfaces públicas. Evidencia en `runs/subagents/2026-12-14-k{1,2,3,4,5}-*/`.
>
> **Decisiones del dueño, 2026-12-12** (chat; se citan verbatim y en el orden en que las dio):
> (1) **RS1** — «dale, pero no vamos a reemplazar sldb ahora»: el criterio de la prueba sobre el
> sldb actual queda aprobado y el reemplazo de sldb queda **diferido**, no ejecutado
> (`12 §1` fila `RS1`). (2) **`D-G`** — «esto esta fuera del alcance actual»: sale del alcance
> actual, **diferida y no decidida** (`drafts/preguntas-abiertas.md`, fila `D-G`).
> (3) **Modelo semántico, tabla revisada #1-10** (`drafts/decisiones-pendientes.md`, del
> 2026-12-01) — «dale»: ratificada; la tabla queda como historia de las propuestas.
> (4) **Inferencias del equipo sobre spec 16 y los anillos** (`M1e`, `16-det`, `P1-linea`,
> `A1.1`) — «dale»: ratificadas. (5) **Descartar las preguntas de la era del store** (`U1`,
> `F1-H3`, `RENOMBRAR`, `K1f-campo`, `LATIDO` —salvo la pieza que ya respondió el sensor por
> git—, `S2b-anclas`) — «dale»: obsoletas desde la retirada de la superficie de store el
> 2026-12-02 (nota siguiente en este archivo). (6) **Primera release** — «dale»:
> **autorizada**; se ejecuta en su propia tarea y aquí solo queda registrada. El detalle, fila
> por fila, en `drafts/preguntas-abiertas.md` («Cerradas el 2026-12-12»).

> **Nota 2026-12-13: la primera release está publicada.** `v2.0.0-alpha.2` salió el 2026-12-13
> (`gh release view v2.0.0-alpha.2`), con los cinco bundles por plataforma y sus pods; `v2.0.0-alpha.1`
> había salido el 2026-12-12 y quedó superada. Las dos salieron con el flujo de
> `.github/workflows/release.yml` (tag `v*` → matriz de pods → `bb lint`/`test`/`oracle` → aprobación
> del entorno `release` → `softprops`); desde el 2026-12-13 ese flujo corre además `python/tests`, paso
> que **alpha.2 no tuvo** porque se publicó antes. Así que la nota del 2026-11-16 que dice «no hay
> release publicada» queda como historia: **el proyecto sigue en rearquitectura, pero ya entrega un
> bundle ejecutable**, y el envoltorio Python (`docs/v2/18` §6, `python/kimun/`) viaja en ese árbol con
> su propio gate en CI. El `python/` que la nota del 2026-11-16 da por borrado es el adaptador viejo, no
> éste: el de hoy se escribió el 2026-12-13 y sólo habla con el CLI y con `serve`.

> **Nota 2026-12-02.** El módulo en cuarentena `kimun.legacy.*` y el store anterior (`.kimun/objects`, `stores init|check|verify`, `docs *`, `models *`, `find`, `edges`, `graph`, `semantic`, `include build`) quedaron retirados. La superficie activa corre sin store sobre declaraciones Clojure en `kimun/`, paquetes por anillos (`kimun/packages/`), proyecciones (`def-projection` + SHACL) y monitoreo con git (`.kimun/seen.edn` como único puntero opcional).
>
> **Nota 2026-11-16.** El 2026-11-15 el dueño cambió el marco y el 2026-11-16 aprobó un plan
> (`drafts/plan-producto.md`, con su avance al final; palabras del dueño en `drafts/sesion-2026-11-15.md`;
> diseños, borradores del coordinador, en `drafts/diseno-{declaraciones,evaluar,generar}.md`). Estado real:
> kimun está **en rearquitectura** y no hay release publicada. Hay, sin store, declaraciones en Clojure
> evaluadas a proposiciones (`declare read|add|anchors|terms|about|members`) y `kimun mcp`; y el sensor que
> pregunta a git (`stores changed|seen`; `sense|health|heartbeat` con `:scope`). Se borraron `python/`, los
> adaptadores, los formatos de store anteriores al 4, la paridad v1, journal, packs y `docs status`. **En
> curso en esa fecha**: `declare generate` (entregado: corrección 2026-12-12, abajo). **No existe todavía**: nodos de código, relaciones como nodos, varias clases por
> nodo, que las declaraciones reemplacen al store, la capa G. Las secciones
> de abajo conservan el texto del 2026-10-09 salvo donde se indica; las decisiones 48–56 son las del dueño.
>
> **Corrección 2026-12-12**, verificada contra el código, de la lista de «no existe todavía» de la
> nota anterior. **Generar desde las proposiciones ya existe**: `components/declare/src/kimun/declare/generate.cljc`
> (`run`, `preview`, `select-recipes`, `writeback-plan`), llamado desde
> `components/ops/src/kimun/ops/sdk.cljc`, `components/doctor/src/kimun/doctor/doctor.cljc` y
> `components/declare/src/kimun/declare/authoring.cljc`. Siguen sin existir, comprobado hoy: **nodos de código**
> (`components/code/src/kimun/code/` tiene solo anclas —`anchors.cljc`, `cli.cljc`, `grammars.cljc`—, ningún nodo
> del grafo); **relaciones como nodos** (una relación se registra como declaración en `db.cljc:108-140`
> y solo se reifica en la proyección RDF, `components/rdf/src/kimun/rdf/turtle.cljc`); **varias clases por
> nodo** (`:class` aparece solo en especificaciones de hook y de documento, `db.cljc:424,559`); **que las
> declaraciones reemplacen al store** (el store sigue siendo la fuente de `stores changed|seen`); y la
> **capa G**, que además es un paquete aparte por decisión 43 (`12 §`«wittgenstein») y no vive en
> `src/`.
> **Corrección 2026-12-14**: **los nodos de código ya existen**, como proposiciones
> (`kimun/packages/code/symbols`, anillo 1, lectores sobre el `:code` del adaptador genérico de
> tree-sitter): un símbolo *es* su ancla `(at ruta {:symbol …})` y el archivo `(at ruta)`, con
> `identifier`, `isPartOf`, `signature`, `language`, `type` y `decorator`, y `Command`/`Argument`
> para comandos de CLI. Medido hoy en este repo: `kimun declare read` → 5.473 proposiciones
> leídas, 5.525 posiciones con nodo ancla sobre 163 archivos de código, 0 errores de lectura
> (`identifier` 871, `isPartOf` 871, `signature` 784, `language` 163, `type` 1.034);
> `kimun.code-packages-test` y `kimun.architecture-self-index-test` en verde. **Varias clases
> por nodo ya funcionan**: `db/type-bindings` deriva un binding de cada `isa` afirmado —de un
> lector o de la declaración— además de los que registra `:bind-type` (el registrado gana su
> par); `db/typed-nodes` y el grafo los leen (`graph node nota-1` → `:types ["Doc" "Task"]`,
> comprobado hoy en un proyecto de prueba; `views/graph.cljc` usa `db/type-bindings`).
> **Relaciones como nodos también existen**: una proposición se nombra `prop:<id>` —en una
> declaración de otro archivo o desde un lector— y es un nodo del grafo (`graph node prop:<id>`
> → `kind: proposition`, con lo que dice de ella y lo que dice ella; `declare about
> --proposition ID` da su registro), comprobado hoy en un proyecto de prueba con dos lectores.
> El nodo `prop:<id>` reifica su tripleta en el grafo: aristas `vocab.rdf/subject`,
> `vocab.rdf/predicate` y `vocab.rdf/object` hacia los tres términos que une (`views/graph.cljc`,
> `reify-proposition-nodes`); la proyección RDF reifica así todas las proposiciones
> (`rdf:Statement`, `components/rdf/src/kimun/rdf/turtle.cljc`). Queda sin existir la **capa G**
> (pendiente de `D-G`). **Que las declaraciones
> reemplacen al store** ya no aplica: el store se retiró el 2026-12-02 (nota de arriba);
> `kimun stores seen` contesta `{:head … :behind false}` con `"store": null` desde git y
> `.kimun/seen.edn` (comprobado hoy).
> Las secciones de abajo conservan el texto del 2026-10-09 salvo §1 y las cifras de suite de §2 (al día 2026-12-14); las decisiones 48–56 son las del dueño.

> Solo estado actual y decisiones vigentes. La autoridad y el orden de lectura están en
> `docs/v2/README.md`. Los pendientes, en `12-ecosistema-y-pendientes.md`. La historia
> (pista S, drawer pre-v2, evidencia de los gates de cero contexto) está en `docs/archive/`.

## 1. Qué hay hoy

> Actualizada el 2026-12-16 al layout Polylith (`docs/v2/19-polylith.md`): el código vive en
> `components/<c>/src/kimun/<c>/` detrás de `kimun.<c>.interface.*`, más las bases `cli`,
> `http` y `mcp`; los nombres `kernel.*`/`lib.*`/`face.*` de antes son historia.

kimun es Clojure `.cljc` sobre Babashka, **sin store**: proposiciones `(R A B)` en contexto,
identidad por contenido SHA-256 (el hash detecta mutaciones, no es identidad — `14 §21`) y
superficies que las leen, las consultan y las sirven. Cada capacidad tiene su dueño:

- **Núcleo** — `graph` (`db`, `types`, `literal`, `hierarchy`, `odrl`) y `base` (`ref`,
  `canon`): el grafo inmutable de proposiciones, sus clases de nodo y de relación, la
  procedencia (`:how`, `:by`) y la identidad canónica. `query` (Datalog) lo consulta y `support`
  calcula lo que un cambio sostiene. `isa` es builtin también en las declaraciones.
- **Anclaje y lenguajes** — `anchoring` y `trees`; las lenguas viven en `markdown`, `clojure`,
  `yaml` y `code` (adaptador genérico de tree-sitter para Python/JS/TS/TSX/SQL), con el
  registro en `languages`. El pod (`pods/treesitter`, puerto `ports`) es el único parser; las
  anclas se exportan como Web Annotation. Los PDF entran por `pdf`: un extractor (PyMuPDF,
  si no poppler) da bloques con página y caja, y `kimun pdf ingest` escribe una proyección
  `<nombre>.pdf.md` derivada.
- **Proyecciones y modelos** — `projection` (escritura transaccional con lock, rollback y
  `prov:Activity`) y `models` (`def-projection` con forma SHACL, herencia de clases,
  `fields get|set`, `extract|render|validate`, roundtrip con igualdad semántica aparte de la
  de bytes; `:edit-policy` acepta una política ODRL).
- **Declaraciones y sesión** — `declare` y `session`: `declare
  read|add|remove|anchors|terms|about|members|generate|preview` evalúan archivos Clojure bajo
  `kimun/` con `sci` aislado; los lectores por clase y las recetas de `generated` (también por
  miembros de una clase leída) corren sobre esas proposiciones.
- **Grafo, RDF y estándares** — `rdf`: Turtle/TriG determinista con PROV-O completo por
  `:how`, SPARQL, SHACL y OWL RL por el adaptador `adapters/semantic`; vocabularios compilados
  en `resources/kimun/vocab/`; `pkg` con `pkg.edn`, anillos y resolución. El valor operacional
  de G (`operational-value`) es un reporte SHACL por contexto (`:true|:false|:unknown`).
- **Escritura y búsqueda (pedidos de legos K1–K6)** — en `ops`: toda escritura pasa por el
  registro de actividades (`refs/kimun/activities`, `kimun history list|show|revert`),
  `edit-file!` con hash esperado, `grep` de contenido, `search-terms` (BM25 sobre términos del
  grafo, `kimun search`, con `--eval` para hit@k/MRR) y aserciones persistentes.
- **Acción y vida** — `action` (hooks y reglas cerradas mutación × clase → acción), `scxml`
  (máquinas de estado del ciclo de vida) y el detector residente de `ops`.
- **Caras** — bases `cli` (`eval`, `repl`, `declare`, `stores`, `types`, `pkg`, `search`,
  `pdf`, `pod`, …), `http` (`serve` seguro por defecto, cuerpo hasta 2 MiB) y `mcp` (46
  herramientas sobre stdio, más extensiones de proceso con `--extension`); `code-mode` (SDK de
  solo lectura en un subproceso). Cliente Python en `python/kimun` (`bb wheel`).
- **Monitoreo con git** — `stores seen|changed|sense|health|heartbeat` y el puntero opcional
  `.kimun/seen.edn`: git dice qué archivo cambió; dentro de un archivo solo importa lo anclado.
- **Inclusión y empaquetado** — `kimun.include.edn` (`include check|gitignore|hook`), `bb jar`,
  `bb release` (última publicada: `v2.0.0-alpha.3`) y el launcher; el bundle lleva el pod de su
  plataforma, y `kimun pod install|path` lo resuelve para un proyecto que vendoriza kimun.
- **No implementado** — el evaluador anclado (rediseño en tarea), los embeddings opcionales
  (tarea) y el spec de la capa G (`G1`, en el drawer).
  Detalle: `06 §6`, `12 §1`.

## 2. Medidas

**Paridad con sldb v1**: suspendida desde el 2026-11-15 (decisión 54). Sus pruebas, scripts y marcador se borraron el 2026-11-16; viven en el historial de git.

**Store real (retirado el 2026-12-02; cifras históricas)** (1.551 documentos migrados de v1; antes → después, `10-escala.md §9`):
`docs show` 187,9 s → 0,37 s; `docs list` 180,3 s → 0,77 s; `stores check` 173,2 s → 18,7 s;
`stores verify` 228,4 s → 32,0 s; `.kimun/` 606 MB → 97,7 MB; migración desde v1 522 s → 71 s.
Abrir y commitear no crecen con la historia.

**Suite** — última corrida completa de `bb test` con el pod (2026-12-14, tras `5cd20c7e`, clases por nodo y proposición como nodo): 853 tests, 8.285 aserciones, 140 namespaces, 0 fallos y 0 errores (`runs/subagents/2026-12-14-relaciones-como-nodos/full-test.txt`); `bb oracle` sin desajustes (14 filas); `include check` limpio. `bb lint`: 166 archivos y 27 paquetes (corrida de este corte).

**Inclusión Wittgenstein (`C01–C28`, 2026-11-14)** — manifiesto `T01` en
`tests/wittgenstein-manifest.md` y `test/fixtures/wittgenstein/manifest.edn`: **28**
capacidades inventariadas (`20` de `W1` `matrix-shrdlu-spec`, `8` de `W2` `Matrix/Matrix`;
**25** `required`, **3** `deferred`: solo diálogo `C18` REPL completo en prosa (la vista mínima
del circuito/señales en `12 §1` y el API de sesión `T13` siguen requeridos), `C24` hipertensor
opt-in, `C28` OWL/UNL; más **5** exclusiones transversales `X01–X05`). Estado honesto en
`kimun` hoy: **0** `implemented`, **12** `partial` (`C01`, `C02`, `C11`, `C12`, `C14`, `C17`,
`C19`, `C20`, `C21`, `C23`, `C26`, `C27`), **5** `direction` (`C03`, `C05`, `C06`, `C07`,
`C13`) y **11** `absent` (`C04`, `C08`, `C09`, `C10`, `C15`, `C16`, `C18`, `C22`, `C24`, `C25`,
`C28`). Ninguna intención marcada como `direction` cuenta como implementada. `D-G` sigue abierta
para el dueño; `D0` ya no (decisión 46): su contrato S–M está derivado y espera a K1.

**Formato 4 de este repo** (desk de 433 KB, 539 documentos; antes = formato 3 de S1b, después
= formato 4): aparente **8,07 MB → 2,51 MB** (objetos 12.494 → 4.808; tree-object 1,65 MB →
3,9 KB; plan 4,03 MB → 907 KB; el registro: anchor externo 172 KB + descriptor 186 KB +
nodo raíz 62 KB + aristas 489 KB). El árbol del documento ya no está en el CAS: vive en
`<store>/cache/` (derivado, gitignored, borrable; 2,26 MB, medido aparte por `bb store-size`).
Detalle en `10-escala.md §11`. Lo que el formato 4 todavía **no** hace: el plan resuelto del
build sigue en el CAS, así que el store no baja de los 433 KB del desk que indexa (`12 §1`).

## 3. Decisiones de diseño (confirmadas por el usuario salvo las marcadas EN REVISIÓN o PENDIENTE)

| # | decisión | dónde |
|---|---|---|
| 1 | `class`/`kind` entran al hash del nodo; mismo texto como `:text` y `:opaque` son dos nodos | `02 §2.1`, `atom-canonical-content-and-node-hashing` |
| 2 | sucesión: `reference`/`binding` siguen al sucesor (en cualquier extremo); `semantic`/`projection` quedan `superseded`; `derived` se invalida | `02 §6.1`, `atom-re-anchoring-rules-under-succession` |
| 3 | el timestamp no entra en el id de arista: misma afirmación por el mismo origen = una arista | `02 §3.2`, `atom-evidence-required-per-edge-type` |
| 4 | ids de árbol nominales (ULID), descriptor en CAS, Revision de 8 campos | `02 §3.1, §5`, `atom-revision-id-edge-set-and-diff` |
| 5 | primer slice: SHA-256, backend de archivos, validación solo en Babashka, M/G como datos | `02 §8.1`, `atom-first-slice-runtime-choices` |
| 6 | **árboles de posiciones** (Git-like): un nodo puede ocurrir N veces en un árbol; ownership por path; op `:detach` | `02 §3.1, §5.1`, `atom-decision-trees-are-trees-of-positions-git-like` |
| 7 | superficie Markdown como **perfil cerrado** (SLDB-MD): fuera del perfil = opaco; marcas inline viven en el bloque, las hojas de texto son puras y compartidas; `_` nunca es énfasis; párrafos canónicos de una línea | `04`, `atom-sldb-md-profile-…`, `atom-inline-marks-live-on-the-block-…` |
| 8 | no hay Lisp aparte (EDN + SCI); kernel `.cljc` con hosts como adaptadores. La parte "cero Rust" queda **reemplazada por la 19** (2026-10-06) | `02 §8`, `atom-decision-no-separate-lisp-metalanguage`, `atom-decision-no-rust-in-the-repository` → decisión 19 |
| 9 | los estados deterministas son **tres** (`intact`/`superseded`/`orphan`), se calculan **por extremo** y la arista toma el peor; `drifted` es un `orphan` que la reconciliación supo nombrar, no un cuarto estado | `02 §6.2, §6.5`, `atom-anchor-state-is-derived-and-computed-per-endpoint`, `atom-drifted-is-a-reconciled-orphan` |
| 10 | una propuesta de reconciliación vive **fuera del pool**; aceptarla es una transacción `supersedes` cuya única evidencia es el actor: responde quien acepta, no el heurístico | `02 §6.5`, inv. 18 |
| 11 | el `:fingerprint` externo es `<alg>:<hex>` con el algoritmo del store; el kernel valida la forma y compara, y qué bytes se digieren es contrato del motor emisor | `02 §6.4`, `atom-external-fingerprint-form-and-who-computes-it` |
| 12 | **un solo producto v2**: sldb v1 y kgdb se congelan (`v1-frozen`); la lectura del evaluador de `pron` se porta aquí (S4, pendiente) | `06`, `08 §1`, plan 2026-09-06 |
| 13 | los modelos son **nodos del árbol**: descriptores EDN como opacos `edn/model` en el árbol `models`, versionados por `:replace` ⇒ `supersedes`, proyectables para auditarse | `07` |
| 14 | **Babashka es el host definitivo del CLI**; el kernel sigue `.cljc`; la paridad Node queda en el drawer (UI) | `08 §2` |
| 15 | rutas **relativas** en `store.edn` (`:links`), índices y export; nunca absolutas (vicio v1) | `06 §2` |
| 16 | toda escritura (evaluador incluido) es un `TransactionPlan`; los derivados se invalidan por `anchor/states` sobre aristas `derived`, sin tracker aparte | `docs/archive/v2/09-evaluador-anclado.md §3–4` |
| 17 | **tres nombres para tres cosas** (2026-09-07): el producto v2 es **`kimun`** (Mapudungun *kimün*); **`pron`** es la KB **y** su evaluador Python en un solo paquete (repo `jpcosec/pron`, pip `pron`), que importa `kinesis`; `knowledge` queda congelado como el legacy de julio. Nada de v2 usa la palabra `knowledge` como identificador | `08 §0` |
| 18 | **v1 sigue en v1** (2026-10-06): los consumidores de sldb v1 (deskops, pron, legos, UIs…) se quedan en v1 por ahora; kimun avanza sin migrarlos. Como kimun no está desplegado, sus stores y su historial se pueden regenerar cuando haga falta ("retrackear"): la paridad byte a byte con v1 es referencia, no obligación | `12-ecosistema-y-pendientes.md` |
| 19 | **política de lenguajes** (2026-10-06): la lógica de alto nivel se escribe mayormente en Clojure (kernel `.cljc`, superficies, CLI). Se admiten servicios nativos (Rust, C, Zig, Go…) si son fácilmente portables y empaquetables por plataforma, y plugins en cualquier lenguaje (Python, Java, JS/TS…) para no reimplementar lo que ya existe. Condición: pocos y con frontera clara — un protocolo documentado (pods de Babashka; el subsistema de adaptadores se borró el 2026-11-15), nunca lógica de dominio repartida entre lenguajes. Primer candidato: tree-sitter (C) como pod para el parseo de Markdown y código | decisión del dueño (2026-10-06) |
| 20 | **los namespaces del código pasan de `sldb.*` a `kimun.*`** (2026-10-08), solo en este repo: `sldb.kernel.*` → `kimun.kernel.*`, `sldb.host.*` → `kimun.host.*`, `sldb.surface.markdown.*` → `kimun.surface.markdown.*`. Los **identificadores de datos** se mantienen intactos porque entran en los hashes: nombres de engine (`sldb.surface.markdown`), ids de nodo `sldb://…`, tag lang `sldb/tag`, contextos `sldb/semantic/…`, contrato de export `sldb_kgdb_semantic_export` y keywords de error/formato. El lint de anillos resuelve el prefijo más específico, así que `kimun.kernel./host./surface.markdown.` conservan las mismas reglas | `03 §1` |
| 21 | **autoridad por clase** (2026-10-08): bytes → archivo (+git); estructura → pool como caché verificable; hechos → pool, decisiones humanas además como documentos. Revisa `01 §4` (principio 1) | `14 §2` |
| 22 | todo hecho vive en un `W_i`; contexto por defecto = el documento `source`; ruteo entre contextos solo por proyecciones promovidas | `14 §3` |
| 23 | `R`, `A`, `B` son posiciones en taxonomías con herencia; las propiedades algebraicas de `R` se declaran por contexto; el vocabulario `L_i` es un documento `source` | `14 §4` |
| 24 | **(EN REVISIÓN, ver `drafts/capa-g-dudas.md`)** afirmación = `:status` en evidencia de arista `projection`; `V`/`S` índice derivado por `(hecho, W_i)`; nada pasa a `TRUE` sin decisión registrada | `14 §5` |
| 25 | conflicto lógico = propuesta fuera del pool; se resuelve por transacción; nunca en silencio | `14 §6` |
| 26 | cada `W_i` se evalúa como matrices booleanas por relación; índices derivados; nunca `p×p` global; motor = implementación | `14 §8` |
| 27 | **formato 4 del store**: registro por documento (anchor + clase + hash raíz + hash de contenido); el árbol/bloques/nodos de un documento con archivo son caché verificable (root hash + posiciones referenciadas, `<store>/cache/`); contenido por referencia con `inline` por caso; log como caché bajo `:git :ignore`; decisiones humanas como documentos | `14 §10`, `14 §18–§19` |
| 28 | modelo = símbolo-tipo + selector + proyecciones; el template de v1 es un caso especial; la paridad v1 es su regresión | `14 §9` |
| 29 | tree-sitter como pod es el parser de la capa M, por fases; SLDB-MD sigue como perfil cerrado; `blocks.cljc` como oráculo hasta paridad byte a byte | `14 §11`, spike R2 |
| 30 | Datalog para la consulta de G; Datalevin (pod) candidato con respaldo in-process; índice G derivado | `14 §8`, spike R1 |
| 31 | **(EN REVISIÓN, ver `drafts/capa-g-dudas.md`)** salida de prompt = `proposed` por defecto; políticas de promoción por store/contexto (harness) | `14 §7` |
| 32 | unidad de anclaje = hoja + grafemas NFC | `14 §7` |
| 33 | unidad de escritura = revisión por acción + log de hechos en flujo consolidado | `14 §12` |
| 34 | transversales de primera clase = pack mínimo de autodescripción (clase de datos, procedencia, contexto, kimun mismo); texto y código | `14 §12`, `§16 P13` |
| 35 | cualquiera propone; el humano tiene la autoridad máxima; UI por definir | `14 §12` |
| 36 | el diccionario de signos cortos es otro grafo, por contexto | `14 §16 P14` |
| 37 | hechos de la forma más simple + caché de derivados por inputs | `14 §12` |
| 38 | embeddings sin idioma fijo ni plantilla; modelo multilingüe; `dog/perro/hund` misma vecindad es un test | `14 §16 P15` |
| 39 | lenguaje de selección por spike en etapa A; índice por revisión derivado también en `:git :track` | `14 §12` |
| 40 | **un documento se lee bajo el contrato con el que se escribió** (A1, 2026-10-08): la evidencia de la arista `reference` root→fuente registra `:contract` = id del descriptor, y la sucesión del modelo no la toca; `docs show\|list`, `fields`, `sections`, `find`, `edges` y `stores check\|health` leen ese descriptor (el nodo viejo sigue en el CAS) hasta que `docs update` o `stores update` o `models define --backfill` re-renderizan el payload registrado bajo el contrato actual. Un documento sin `:contract` (previo a A1 o migrado de v1) cae al contrato actual | `06`, `07 §1` |
| 41 | **todo documento es instancia de una clase** (2026-10-09): genérico = estructura tree-sitter a la granularidad del perfil (por store); gobernado = un modelo; lo que no calza se resuelve por herencia (Clojure `derive`/`isa?`); una clase cambiada es otra clase (inmutable) | `14 §18` |
| 42 | **anclaje y generación son modelos distintos**: el de anclaje selecciona lo que se ancla al leer (lo no seleccionado no entra al store); el de generación produce texto; el template de v1 confundía ambos y el round-trip estricto deja de ser obligación. El azúcar se observa en el nodo (sin anclaje / fórmula o string fijo en generación). Documentos **source** (el archivo es la verdad) vs **generados** (la verdad son los datos de la instancia; el desk de este repo es generado) | `14 §18.7–9` |
| 43 | **tres capas**: caché (recomputable, borrable), store estable (hashes y anchors del ambiente para detectar mutaciones y reconciliar; nunca contenido) y grafo (modelos, clases, capa G) como paquete aparte sobre la base | `14 §19` |
| 44 | **trackeable vs trackeado**: el Merkle del store estable va sobre lo trackeado (lo que alimenta el grafo), organizado **por ruta** (no por clase), para bajar por la rama que cambió y reconciliar localmente; de un documento solo se guarda/hashea la proyección trackeada; el plan del build va a caché o se elimina | `14 §20` |
| 45 | **formato 4** (implementado, S1c): registro por documento (anchor + clase + hash raíz + hash de contenido) y árbol/bloques/campos como caché por hash en `<store>/cache/`; el mapa mmap vacío es una constante que no se exige en el CAS | `10 §11`, `14 §18–19` |
| 46 | el hash detecta mutaciones; no es identidad, y tampoco lo es el anclaje estructural (corrección del dueño, 2026-11-14, que sustituye «identidad = lugar»). **Contrato S–M derivado por el concilio (2026-11-15), sin pregunta pendiente al dueño:** la unidad es el hecho detectado, con identidad propia acuñada al marcarla; el anclaje es su referencia vigente, sin identidad de nodo; una observación nueva no es una unidad nueva; la ausencia no termina una unidad (el sensor informa `missing`; cerrar o re-anclar se declara); uno a uno conserva la unidad, y copiar, dividir o fusionar crean unidades nuevas con linaje declarado. Las reglas son inferencias del concilio. Implementación pendiente: K1. Revisa el principio 3 de `01 §4` y las decisiones 1, 3 y 4 en lo que toca a unidades (los valores pueden seguir direccionándose por hash) | `14 §21`, `runs/research/2026-11-15/concilio/d0-contrato-sintesis.md` |
| 47 | **kimun reemplazará el núcleo de sldb, y el wrapper Python va después de la prueba** (dueño, 2026-11-15): el reemplazo está decidido; hoy kimun no está listo para hacerlo (`runs/research/2026-11-15/reemplazo-sldb/preparacion.md`). El wrapper Python para los consumidores se agrega **después** de que kimun esté probadamente funcionando, no antes: `C2` deja de estar retirada y pasa a diferida, detrás de `RS1` (prueba sobre el sldb actual) y `RS2` (contrato estable de superficie). Matiza la decisión 18: los consumidores siguen en v1 hasta entonces. Qué cuenta como «probadamente funcionando» es una propuesta del equipo en `RS1`, pendiente del dueño | `12-ecosistema-y-pendientes.md §1` (`RS1`, `RS2`, `C2`), `runs/research/2026-11-15/reemplazo-sldb/` |
| 48 | **kimun ve, sintetiza y genera; no exige nada al resto** (dueño, 2026-11-15): «Kimun solo ve, sintetiza y genera, no debería exigir nada al resto.» Y: «la regla más importante de este repo, la realidad existe NO en nuestro sistema, sino en el código de afuera.» Lectura del equipo: un documento generado es una materialización desde el grafo, no una fuente | `drafts/sesion-2026-11-15.md §2`, `§11`; `drafts/diseno-declaraciones.md §7` |
| 49 | **las declaraciones son Clojure que corre; el journal y los planes como registro propio sobran** (dueño, 2026-11-15): «Creo que es un poco redundante tener ese comando de journal o no?»; a la pregunta de si las declaraciones deben vivir como formas de Clojure en archivos, con su docstring tipado, y el store ser solo un índice derivado, «Así es.» Lectura del equipo: la historia la lleva el control de versiones del proyecto; el sensor sigue haciendo falta. **No está diseñado** (cómo se escribe el «docstring tipado») | `drafts/sesion-2026-11-15.md §6`, `§10`; `00-nucleo.md 7.1` |
| 50 | **dos niveles de monitoreo; git para el de archivo; rehacer git, diferido** (dueño, 2026-11-15): «1- es el monitoreo "hasta" el nivel de archivo, que es básicamente lo que hace git. 2- el monitoreo "dentro" de los archivos a nivel de fields. Solo lo que está anchored importa a nivel de fields.» Y: «el "rehacer git" déjalo EXPLÍCITAMENTE diferido para después.» Kimun usa git para el nivel de archivo; lo que ya tiene de eso (árbol Merkle por ruta, huella por archivo, revisiones, log) no se sigue construyendo. Dijo además: «dejemos de hablar de identidad porque confunde» | `drafts/sesion-2026-11-15.md §11`; `12 §1` (nota «Rehacer git») |
| 51 | **clases como etiquetas que comprimen** (dueño, 2026-11-15): «Pongámosle contexto, namespace, clase, tipo, etc. da lo mismo.»; «La gracia de poder hacer clases es que así podemos reutilizar código, lo que haría que indexar muchas cosas iguales sea una declaración en lista nomás.» Un nodo lleva varias clases, una por eje, y los nombres con puntos son jerarquía («correcto») | `drafts/sesion-2026-11-15.md §1`, `§10`, `§11` |
| 52 | **dos cachés** (dueño, 2026-11-15): «tenemos 2 tipos de cache»: el generado «TIENE que separarse entre código comprimido (piensa en git) y código explícito». Comprimido = lo que kimun genera al indexar en masa, para máquinas y desechable; explícito = lo que importa, expandido y legible (confirmado por el dueño: «estás en lo correcto») | `drafts/sesion-2026-11-15.md §11`; `drafts/diseno-declaraciones.md §6` |
| 53 | **todo lo que generaba SLDB es materialización desde modelos** (dueño, 2026-11-15): «TODOS los documentos que genera SLDB siguen lo mismo. Pasarían a ser MATERIALIZACIONES DESDE MODELOS. Los documentos fuentes son los documentos fuentes de cualquier otro proyecto tal y como si no usara NADA de kimun/sldb/deskops.» Redefine `M2` (`12 §1`): no es regenerar modelos para leer los Markdown del desk como fuentes | `drafts/sesion-2026-11-15.md §4` |
| 54 | **la paridad con v1 queda suspendida** (dueño, 2026-11-15): «olvidémonos de la paridad con v1 hasta que terminemos esta "rearquitecturización" que estamos haciendo.» Suspendida, no borrada; un corte que cambie el comportamiento a propósito retira o ajusta la prueba de paridad diciéndolo | `drafts/sesion-2026-11-15.md §8`; `12 §1` |
| 55 | **nada se borra sin marcar; la limpieza se declara por proyecto y tipo de dato** (dueño, 2026-11-15): «no deberíamos borrar nada así automáticamente, algo que nada referencia se marca como "borrado" y luego si queremos por ejemplo reducir el caché o limpiar se quita.» y «eso debería poder declararse por cada proyecto y según cada tipo de dato.» Supuesto del equipo, sin confirmar: sin política declarada no se quita nada | `drafts/sesion-2026-11-15.md §5` |
| 56 | **borrar la grasa** (dueño, 2026-11-15): «necesito que borres toda la grasa, incluidos esos adaptadores. No tengas cuidado, todo lo que se borra vive en el historial git.» Hecho ese día: `python/`, el subsistema de adaptadores, los formatos de store viejos y el código muerto del kernel y el host; el resto, en el plan (`drafts/plan-producto.md`, etapas 0–2). Sobre las ideas de arquitectura: «Creo que lo que traza las fronteras al final es clean_code, NO duplicar fronteras» | `drafts/sesion-2026-11-15.md §3`, `§9`; `drafts/plan-producto.md` |

## 4. Elecciones del coordinador, revisables por el dueño (2026-11-16)

No son decisiones del dueño: las tomó el coordinador al diseñar o integrar, y el dueño puede cambiarlas. Las palabras del dueño están en las filas 48–56.

| elección | qué se hizo | referencia |
|---|---|---|
| dónde vive el puntero «miré hasta este commit» | en `<store>/seen.edn` (`{:commit sha}`), fuera del log; se mueve con `stores seen --set COMMIT` (COMMIT obligatorio; `HEAD` vale) y `include build`; sin puntero, `stores changed` pide `--since` | `drafts/diseno-declaraciones.md §4`; `runs/subagents/2026-11-16-puntero/REPORT.md` |
| la forma de las declaraciones | archivos Clojure bajo `kimun/`; el contexto es el `ns` (con docstring); una relación se define con `(relation nombre "docstring")`; se evalúa aislada con `sci`; un contexto requiere a otro con `(:require [a :refer [r]])` y `:r` sale calificado `a/r`; los nodos salen etiquetados (`{:term}`, `{:proposition}`, `{:anchor}`, `{:files}`) | `drafts/diseno-evaluar.md` §2, §9–§12; `runs/subagents/2026-11-16-evaluar/REPORT.md`, `…-proyecto-declaraciones/REPORT.md` |
| `serve` sin token en loopback | `Host` debe ser loopback con el puerto del servidor, un `Origin` ajeno se rechaza (salvo `/health`), todo `POST` con cuerpo exige `application/json`, y `--cors` exige token; fuera de loopback sin token no arranca | `runs/subagents/2026-11-16-serve-seguro/REPORT.md` («Decisión del coordinador, punto 3») |
| la raíz del proyecto | el directorio más cercano, subiendo desde el cwd, que contiene `kimun/`; si ninguno, la raíz del repositorio git; si no, el cwd; las rutas de `(at …)` y `(files …)` son relativas a ella | `drafts/diseno-evaluar.md §11`; `runs/subagents/2026-11-16-preguntar/REPORT.md` («Junta con el corte 3a») |
| los ordinales de `(at …)` | `:n` y los ordinales de título cuentan desde 1 en la declaración (`anchors` cuenta desde 0 por dentro) | `drafts/diseno-evaluar.md §8`; `runs/subagents/2026-11-16-anclas-declaradas/REPORT.md` (ambigüedad 1) |
