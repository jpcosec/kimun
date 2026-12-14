# Arquitectura concéntrica: núcleo BD/REPL, gobernados, tipado universal y CLI por plugins

> **SUPERADO (2026-12-09).** Lo reemplazan `diseno-kernel-en-modulos.md` (código) y
> `diseno-anillos-templates-y-paquetes.md` (dato). Los namespaces de abajo (`kimun.host.*`,
> `kimun.engine.*`, `kimun.surface.*`, `kimun.plugins.*`, `kimun.cli.*`) ya no existen. Se conserva como historia.

> Borrador de diseño del coordinador (2026-11-27) a partir del mandato del dueño en [sesion-2026-11-27.md](file:///mnt/ssd/proyectos/kimun/docs/v2/drafts/sesion-2026-11-27.md).

## 1. Cinco anillos concéntricos estrictos (`ring n` → solo `ring < n`)

El validador estático `scripts/check_rings.clj` (`bb lint`) hace cumplir estas fronteras, incluyendo `requiring-resolve` estáticos hacia afuera:

| anillo | prefijo | qué puede requerir | prohibido |
|---|---|---|---|
| 0 (núcleo puro) | `kimun.kernel.*` | `clojure.*`, `kimun.kernel.*` | `#?` (salvo `err.cljc`), `atom`/`ref` globales, I/O, host/surface/plugins/cli |
| 1 (adaptadores) | `kimun.host.*` | `clojure.*`, `kimun.kernel.*`, `kimun.host.*`, `babashka.*` | `engine`, `surface`, `graph`, `plugins`, `cli` |
| 2 (motor y Markdown base) | `kimun.engine.*`, `kimun.surface.markdown.*` | anillos `<= 2`, `babashka.*`, `sci.*` | `kimun.surface.*` (fuera de markdown), `kimun.graph.*`, `kimun.plugins.*`, `kimun.cli.*` |
| 3 (superficies, grafo y plugins) | `kimun.surface.*`, `kimun.graph.*`, `kimun.plugins.*` | anillos `<= 3`, `cheshire.*`, `clj-yaml.*`, `org.httpkit.*`, `sci.*` (`kimun.graph.*` además puede usarse desde `plugins` y `cli`, nunca desde el kernel/base) | **`kimun.cli.*`** |
| 4 (CLI y tests) | `kimun.cli.*`, tests | todos los anillos | — |

Para cortar de raíz las fugas previas de superficie → CLI:
- `kimun.kernel.envelope` aloja `ok`, `failure` y `exit-code`.
- `kimun.surface.errors` aloja `wrap`.
- `kimun.surface.store-io` aloja apertura/resolución de almacenes y `*wait*`.
- `kimun.surface.http*` y `kimun.surface.mcp` reciben el despachador `:run` por inyección (`ctx`) en lugar de requerir o hacer `requiring-resolve` sobre `kimun.cli.main`.

## 2. Núcleo dual: Base de Datos Datomic/Datalog tipada + REPL de S-expressions

- **`kimun.kernel.types`** (anillo 0): reconocimiento puro de tipos de nodo (`:term`, `:anchor`, `:files`, `:generated`, `:proposition`, `:literal`), taxonomía por puntos (`UI.view.dashboard` ⊂ `UI.view` ⊂ `UI`) y validación de esquemas de definiciones (`def-type`, `def-plugin`, `def-command`).
- **`kimun.kernel.db`** (anillo 0): valor inmutable con transacciones ordenadas `(transact db host ops)`:
  - `:def-relation`, `:assert` (proposiciones con `:id` canónico y deduplicación `:also-at`)
  - `:def-type`, `:bind-type` (además registra la proposición `isa` en la BD)
  - `:def-plugin`, `:def-command`
  - Consultas puras: `terms`, `about` (por término **y por `{:proposition id}`**), `about-path`, `typed-nodes`, `q`, `types`, `plugins`, `commands`, `summary`.
- **`kimun.kernel.datalog`** (anillo 0): esquema canónico estilo Datomic (`kimun-schema`), proyección pura `db->tx-data` y `db->datoms`, y motor Datalog en anillo 0 (`q` con `[:find ... :in ... :where ...]`, joins, predicados, `not` y reglas recursivas + `pull`).
- **`kimun.host.datalevin`** (anillo 1): adaptador perezoso hacia el pod `huahaiy/datalevin` (`1.2.10`), descubrimiento del binario `dtlv` (`KIMUN_DATALEVIN_POD`, `<bb>/../lib/dtlv`, `~/.babashka/pods`), conexiones LMDB durables, `sync-kernel-db!`, `transact!`, `q` y `pull`.
- **`kimun.kernel.repl`** (anillo 0): evaluador puro de S-expressions sobre el estado de `db` (`def-relation`, `assert-prop`, `def-type`, `type-of`, `q` con patrones o Datalog, `d-q`, `d-pull`, `d-schema`, `about`, `about-path`, `terms`, `typed`, `types`, `plugins`, `commands`, `relations`, `summary`).
- **`kimun.engine.session`** (anillo 2): sesión REPL viva con `sci` + `kimun.kernel.db` (y `:datalevin-dir` opcional sincronizado a LMDB) que carga los archivos gobernados del proyecto (`kimun/**/*.clj`) y los plugins gobernados (`kimun/plugins/*.clj`), mantiene la BD y los handlers en evolución y permite evaluar S-expressions arbitrarias y Datalog con `(eval! session code)`.

## 3. Artefactos gobernados y compactación de AST

- **Gobernados (en git, legibles):** modelos, plugins, definiciones de tipos y declaraciones Clojure del proyecto bajo `kimun/`. Los contextos de declaración exportan tanto `relation` como helpers `def`/`defn` compartibles vía `:require`.
- **Caché comprimido:** derivado y desechable por hash de git.
- **Compactación de AST (`kimun.engine.ast-compact`):**
  - Poda hojas de texto no gobernadas conservando huellas/rangos e índices.
  - Colapsa secuencias homogéneas de `>= 3` bloques hermanos en un nodo `{:type :compacted-run :block-type ... :count n :hash ...}` para contener el tamaño del AST.
  - Infiere firmas estructurales (`infer-structure`, `cluster-structures`) de documentos y conjuntos heterogéneos.

## 4. Tipado universal (documentos, secciones, frases, código y docstrings)

- **Frontmatter tolerante:** `frontmatter-end` en `surface.markdown.cst` soporta líneas en blanco dentro de escalares multilínea para no perder documentos reales de `deskops`.
- **Anclas y lecturas Clojure ampliadas:** `kimun.surface.clojure-anchors` resuelve `{:defn "n"}`, `{:def "n"}`, `{:ns "x.y"}`, `{:docstring "n"}` y `{:ns-docstring "x.y"}`, además de `code-outline` compacto para `reading`.
- **`kimun.plugins.typing`:** evalúa reglas de `(def-type …)` y `(type-of …)` de forma uniforme sobre documentos Markdown, secciones, spans/frases en grafemas, definiciones Clojure y docstrings (`:kind`, `:required-keys`, `:sections`, `:pattern`, `:min-length`, `:max-length`, `:non-blank?`, `:must-include`).

## 5. CLI declarativo por plugins y compilable Babashka

- **`kimun.plugins.core-plugins`** reúne los grupos base del CLI como descriptores declarativos de plugins y los mezcla en tiempo de ejecución con plugins gobernados del proyecto (`kimun/plugins/*.clj`), añadiendo `eval`, `repl`, `plugins`, `types` y detección de archivos generados huérfanos (`.kimun/generated-manifest.edn` en `declare generate --check`).
- **`kimun.plugins.graph-db`** proyecta las proposiciones de `kernel.db` a `kimun.graph.model` para que `graph cycles|path|neighborhood|components|central|isolated|similar|order` funcionen directo sobre proposiciones (y sobre el propio código de Kimun con `kimun/architecture.clj`).
- **`bb jar` + `bb release`** empaquetan todo en un ejecutable Babashka autónomo sin depender de `PATH` de desarrollo, con bandera opcional `--with-datalevin` para incluir `lib/dtlv` junto a `lib/pod-kimun-treesitter` (sin alterar el bundle determinista por defecto).
