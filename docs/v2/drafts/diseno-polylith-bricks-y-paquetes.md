---
estado: borrador
posee: diseño del «Polylith semántico por anillos» (auditoría del 2026-12-19 y decisiones D1–D9)
fuentes: [talk.md (conversación del 2026-12-19), desk/drawer/plans/polylith-bricks-y-repl/README.md]
al: 2026-12-21
---

> **Nota 2026-12-21.** Lo que importa hoy de este diseño es el modelo de **conos** (un producto
> ensambla el núcleo más la clausura de dependencias de su base), descrito en
> `docs/v2/19-polylith.md`; el eje «por anillos» de las secciones 2.1 y 2.2 quedó superado por ese
> modelo, y el campo `:ring` de los `brick.edn` es solo una guarda de monotonía. Las cifras de la
> sección 1 son las del 2026-12-19. Queda abierto alinear `D3` con los manifiestos (`query`,
> `support` y `action` están fuera del núcleo estricto pero figuran en `:ring 0`) y que kimun se
> declare con `specir.core` (`bitacora.md`).

# Gran Polylith semántico por anillos: bricks, packages, validaciones y descarga de mantenimiento

> Borrador de diseño y auditoría estructural (`2026-12-19`). No autoritativo hasta revisión del dueño.
>
> **Fuentes:** [`principios.md`](../principios.md), [`19-polylith.md`](../19-polylith.md), [`diseno-anillos-templates-y-paquetes.md`](diseno-anillos-templates-y-paquetes.md), [`desk/drawer/plans/taxonomia-de-ontologias/README.md`](../../../desk/drawer/plans/taxonomia-de-ontologias/README.md), [`scripts/check_rings.clj`](../../../scripts/check_rings.clj), [`kimun/architecture.clj`](../../../kimun/architecture.clj) y auditoría directa del árbol actual al `2026-12-19`.

## Propósito

Unificar la arquitectura del ecosistema kimun bajo un solo modelo —un **«gran Polylith semántico por anillos»**— donde cada producto o capacidad (`deskops`, `specIR`, `legos`, `tutor-apoe`, `mcp` con Code Mode en S-expressions, `api`/`http`, `cli`, `ui`) es un *package* compuesto de *bricks* autodocumentados (servicios propios o pods/adaptadores externos), todos opcionales salvo el núcleo base, ordenados desde el centro más estable hacia la periferia más cambiante.

El objetivo práctico no es agregar abstracción por deporte, sino **reducir la cantidad de piezas imperativas propias («weas bacanes») que mantener**, fijando:

1. Una arquitectura declarada en un solo lugar y legible por máquina.
2. Validaciones estáticas y contratos tipo «clases» en Clojure/Babashka por encima de `poly check`.
3. La lista exacta de brechas actuales respecto a ese modelo y los cambios para cerrarlas.
4. Qué partes conviene mover a pods Rust, librerías/pods Clojure o CLIs estándar, cuáles dejar como adaptadores Python pequeños y cuáles mantener sí o sí en Clojure puro.

---

## 1. Diagnóstico del punto de partida (mediciones al 2026-12-19)

### 1.1 Fotografía cuantitativa del repositorio

| Capa / artefacto | Cantidad | Archivos | LOC | Notas |
|---|---|---|---|---|
| `components/*/src` (Clojure/CLJC) | 30 componentes | 265 | **42.368** | [`19-polylith.md`](../19-polylith.md) aún dice 29 (`pdf` se sumó el 2026-12-15 sin actualizar el doc) |
| `bases/cli/src` | 1 base | 27 | 4.093 | CLI principal |
| `bases/http/src` | 1 base | 5 | 1.197 | `serve` y rutas HTTP |
| `bases/mcp/src` | 1 base | 3 | 628 | Servidor stdio + 46 tools hardcodeadas |
| **Total Clojure productivo** | **33 bricks** | **300** | **48.286** | Sin contar tests |
| `projects/kimun/deps.edn` | **1 proyecto** | 1 | 2 | Ensambla los 30 componentes + las 3 bases en un solo bundle |
| `pods/treesitter/src` (Rust) | 1 pod | 2 | **625** | Único parser sintáctico nativo |
| `adapters/semantic/kimun_semantic` (Python) | 1 adaptador | 4 | 505 | `rdflib`, `owlrl`, `pyshacl`, `pyoxigraph` |
| `adapters/pdf` (Python) | 1 adaptador | 1 | 114 | PyMuPDF / fallback `pdftotext -bbox` |
| `adapters/embeddings` (Python) | 1 adaptador | 2 | 138 | fastembed multilingüe opcional |
| `python/kimun` (cliente Python) | 1 paquete | 13 | 1.437 | Envoltorio sobre CLI y `serve` |
| Paquetes `pkg.edn` | **27 manifiestos** | 27 | — | 21 vocabularios en `resources/kimun/vocab/packages/` + 6 en `kimun/packages/` (`code/symbols`, `sldb/{addresses,cli,docs,migrate,onto}`) |

### 1.2 Componentes más grandes (`components/*/src`, LOC)

| Componente | Archivos | LOC | `%` de `components/` |
|---|---|---|---|
| `ops` | 47 | **9.132** | **21,6 %** |
| `declare` | 22 | **5.666** | 13,4 % |
| `models` | 26 | 3.399 | 8,0 % |
| `session` | 7 | 3.017 | 7,1 % |
| `rdf` | 19 | 2.858 | 6,7 % |
| `pkg` | 9 | 1.925 | 4,5 % |
| `query` | 2 | 1.817 | 4,3 % |
| `graph` | 10 | 1.684 | 4,0 % |
| `markdown` | 16 | 1.679 | 4,0 % |
| `ports` | 21 | 1.450 | 3,4 % |
| `analysis` | 9 | 1.100 | 2,6 % |
| `notation` | 7 | 1.083 | 2,6 % |
| `action` | 6 | 1.034 | 2,4 % |
| `code` | 6 | 954 | 2,3 % |
| Resto (16 componentes: `scxml` 758, `views` 752, `anchoring` 522, `typing` 473, `base` 450, `clojure` 428, `projection` 398, `links` 365, `support` 317, `code-mode` 230, `pdf` 168, `languages` 167, `yaml` 158, `errors` 144, `trees` 139, `out` 101) | 62 | 5.569 | 13,1 % |

### 1.3 Problema raíz

Hoy coexisten **dos sistemas de modularidad que no se hablan**:

1. **Polylith de código** (`components/`, `bases/`, `projects/kimun/`, `poly check` + `scripts/check_rings.clj`), con reglas hardcodeadas en tablas dentro del script de lint.
2. **Anillos de paquetes de datos** (`pkg.edn` en `resources/kimun/vocab/packages/` y `kimun/packages/`, validados parcialmente por `check-packages` y `kimun.pkg.{manifest,contracts,governance}`).

Los pods nativos (`pods/treesitter`, `dtlv`) y los adaptadores externos (`adapters/{semantic,pdf,embeddings}`) quedan **fuera de ambos manifiestos**: no declaran anillo, contrato implementado, fallback ni dependencias en un formato común.

---

## 2. Arquitectura objetivo: «Gran Polylith semántico por anillos»

> **Principio 9 ([`principios.md`](../principios.md)):** un anillo o nivel **no es una caja monolítica que se carga entera**. Es una restricción de dirección y estabilidad sobre una **torre de abstracciones** construida encima de un núcleo mínimo. Cada producto (`project` de Polylith) ensambla únicamente el **núcleo obligatorio más el cono mínimo transitivo de bricks** que necesitan las piezas que elige (por ejemplo: `deskops` no carga `owl`, `ui` ni `UML`).

### 2.1 Torre de anillos de dependencia (sentido único hacia adentro)

> **Convención de vocabulario (desambiguada tras el concilio `2026-12-19`):** usamos **anillo (`0–4`)** exclusivamente para dirección de dependencias y estabilidad de bricks/código, y **nivel de conocimiento (`0–3`)** exclusivamente para abstracción del dato (`§9.1`).

```text
Anillo 4 — Dominios, productos y caras (ensamblados por cono mínimo, altamente variables)
           UML · Acme · BPMN · specIR · deskops · legos · tutor-apoe
           cli · http/api · mcp (+ Code Mode S-expr) · ui · migradores (:quarantine? true)
    ↓
Anillo 3 — Ontologías, proyecciones, modelado, I/O y evaluación (opcionales)
           ontologías (:representacion / :transversal / :aspecto)
           specir (proyecciones a estándares con :lost [] + evaluación/doctor)
           models/projection · views · notation · analysis · links
           lenguajes/I/O: markdown · clojure · yaml · code · pdf · workspace-io
           futuros opcionales: ast-grep · lsp · org (Emacs batch)
    ↓
Anillo 2 — Motores derivados, consulta, semántica y ciclo de vida (opcionales)
           datalog (query mínimo / pod datalevin LMDB) · support (sostén)
           shacl · owl · rdf/semantic (adaptador Python) · embeddings · scxml
           action (hooks/reglas cerradas) · detector
    ↓
Anillo 1 — Vocabulario declarativo mínimo sobre (R A B) (parte del núcleo estricto)
           specir.core (macros/DSL declarativo sobre graph; sin evaluación,
                        sin importar declare/pkg/rdf/ontologías)
    ↓
Anillo 0 — Sustrato y contratos base (siempre presente, mínimo y puro)
           base (hash/canon/err/mini-schema) · ports (solo defprotocol)
           graph (R A B) · trees · anchoring
```

**Nota sobre `declare` y `lib-deps` (contradicción resuelta en `D3`):** hoy `components/declare` son **5.666 LOC / 22 archivos** y depende vía `lib-deps` de `analysis → views`, `clojure`, `languages` y `markdown` (y `pkg` depende de `rdf → typing`). Por eso el núcleo estricto (`projects/core`) **no** incluye `declare`, `pkg`, `rdf` ni `views`: arranca en `base`, `ports` (solo protocolos), `graph`, `trees`, `anchoring` y `specir.core` (macros/DSL sobre `graph`). Cada anillo puede contener múltiples bricks independientes y opcionales; la flecha `↓` restringe `anillo(dep) <= anillo(brick)`, sin obligar a cargar un anillo entero.

### 2.2 Las cuatro entidades del ecosistema

| Entidad | Anillo | Obligatoria | Qué es físicamente | Contrato / rol |
|---|---|---|---|---|
| **Brick base (núcleo estricto)** | 0–1 (base común) | **Sí** | Componentes chicos y puros en `components/`: `base`, `ports` (solo protocolos), `graph`, `trees`, `anchoring` y `specir.core` (macros/DSL sobre `graph`, `§2.5`), **sin** `declare`, `pkg`, `rdf`, `views`, `query`, `support`, `action`, `projection` ni `models` (`D3`) | Cerrado a externos; cero I/O concreto, cero estado mutable global, cero `#?` salvo `err.cljc`. Define `(R A B)`, el vocabulario declarativo mínimo proyectable y los protocolos estables. |
| **Brick de ontología** | 1 (datos en `pkg.edn`, con `:layer`) | Según package | Paquete de datos (`pkg.edn` + `*.clj`) con `:layer` (`:representacion`, `:transversal`, `:aspecto`), alineado con [`taxonomia-de-ontologias/README.md`](../../../desk/drawer/plans/taxonomia-de-ontologias/README.md) | Publica términos, clases, relaciones y formas SHACL. Declara su estándar de origen y distingue interfaz pública vs. auxiliares internos. |
| **Brick de servicio** | 2–3 | **No** (opcional e intercambiable) | Componente Clojure (`:kind :clojure`), pod nativo (`:kind :pod`, ej. Rust o Datalevin) o adaptador externo (`:kind :adapter`, ej. Python) | Implementa un `defprotocol` del núcleo (`:implements`). Declara `:fallback` explícito cuando no está instalado. |
| **Package / Producto** | 4 (ensamblado) | Ensamblado por caso | `deskops`, `specIR`, `legos`, `tutor-apoe`, `cli`, `http`/`api`, `mcp` (+ Code Mode S-expr), `ui` | Compone el núcleo estricto + el cono de bricks que necesita (sin monolitizar anillos) y añade su abstracción semántica/funcional encima, autodocumentada. |

**Regla central:** toda pieza del ecosistema tiene un manifiesto EDN legible por máquina. El linter (`bb lint`), el sitio autodocumentado (`pkg doc`), el grafo vivo ([`kimun/architecture.clj`](../../../kimun/architecture.clj)) y el catálogo dinámico de `mcp` / Code Mode se derivan de ese manifiesto — nunca de tablas duplicadas a mano.

### 2.3 Esquema de manifiesto (`brick.edn` + `pkg.edn`, decisión `D1`)

**Decisión `D1`:** `brick.edn` para código/pods/adaptadores y `pkg.edn` solo para ontologías/datos, ambos leídos por un lector común:

```clojure
{:id            'kimun/workspace-io-rust
 :kind          :pod                  ; :clojure | :pod | :adapter | :ontology | :package
 :ring          3                     ; 0 | 1 | 2 | 3 | 4
 :layer         nil                   ; en ring 1 :ontology → :representacion | :transversal | :aspecto
 :optional?     true                  ; false solo para bricks de Anillo 0 (:core)
 :version       "0.1.0"
 :doc           "Búsqueda y edición por spans UTF-8 sobre tree-sitter/ripgrep."
 :implements    ['kimun.ports.io/WorkspaceIO]
 :provides      {:protocols []
                 :terms     []
                 :shapes    []
                 :ops       ['io/grep 'io/apply-edits 'io/read-range]
                 :internal  []}       ; oculto fuera del brick (error 101)
 :requires      {'kimun/ports "0.1.0"}
 :external-libs []                    ; libs permitidas (reemplaza tabla hardcodeada en check_rings.clj)
 :fallback      :degrade              ; :fail | :degrade | {:brick 'kimun/workspace-io-clj}
 :governance    {:lint       {:max-loc 1500 :docstrings? true}
                 :lean       {:required? false}
                 :quarantine? false
                 :retire-when nil}}
```

### 2.4 Diferencia frente a Polylith tradicional

| Aspecto | Polylith tradicional | Gran Polylith semántico (kimun) |
|---|---|---|
| Unidad | Componente (código Clojure detrás de `interface`) | Brick (código Clojure, ontología, pod nativo o adaptador externo) |
| Dirección de dependencias | Acíclica entre componentes | Acíclica **+ monotonía estricta de anillos** (`ring <= :ring`) |
| Opcionalidad | Todo se ensambla por proyecto | Opcionalidad declarada con `:optional?` + `:fallback` verificable |
| Interfaz | Nombres de funciones/vars | `defprotocol` + esquemas de valor + términos públicos de ontología (`:provides`) |
| Documentación | Docstrings y READMEs sueltos | Autodocumentación viva (`pkg doc` + grafo `kimun/architecture.clj` + catálogo MCP/Code Mode) |
| Composición (`project`) | Un bundle JVM/CLI | *Packages* (`deskops`, `specIR`, `legos`, `tutor-apoe`, `mcp`, `api`, `ui`) con abstracción semántica encima |

### 2.5 Partición de `specIR` y capa semántica de los bricks (sin auto-importación)

Para evitar la circularidad entre `kimun`, `legos` y `specIR` —donde hoy los tres repiten conceptos equivalentes (`Piece`, `Port`, `DataType`, `Effect`, `Contract`, `implemented-by`)—, `specIR` se divide en **dos funciones y dos niveles distintos de la torre** (Principio 9):

1. **Bajo nivel (Anillo 1, junto a `(R A B)`) — `specir.core` (vocabulario mínimo declarativo en este repo):**
   - DSL declarativo chico y cerrado (~10 primitivas: `class`/`extends`, `interface`, `brick`/`piece`, `port` `in`/`out`, `datatype`/`field`, `effect`, `constraint`, `anchor`/`doc`) que expande directamente a proposiciones `(R A B)` sobre `graph`.
   - **No importa** `declare`, `pkg`, RDF, OWL, SHACL, PROV-O, ODRL, Acme, IFML ni ningún aspecto de dominio.
   - **No construye el grafo ni evalúa reglas:** solo expresa estructura y documentación en `(R A B)` con validación puramente sintáctica. Así `kimun` y `legos` pueden declararse a sí mismos sin auto-importar motores de alto nivel.
2. **Alto nivel (Anillos 3–4) — `specir` (proyecciones + evaluación):**
   - **Proyecciones:** traduce el vocabulario mínimo hacia los estándares formales (`rdfs:subClassOf`, `acme:Component`/`Port`/`Connector`, `sh:NodeShape`, `odrl:Policy`, `prov:Activity`, `oa:Annotation`, `earl:Assertion`, `UML`, `IFML`, `OpenAPI`, `SARIF`) y hacia vistas, diagramas y documentación.
   - **Evaluación y juicio:** construye el grafo completo, corre Datalog/SPARQL, infiere con OWL, juzga conformidad estructural y documental con SHACL (`TRUE`/`FALSE`/`UNKNOWN`), verifica anclas y alimenta `doctor`/`check`.

**Compuerta de proyectabilidad (contrato contra deriva):** aunque `specir.core` no importa las ontologías estándar, el nivel alto exige una prueba obligatoria de **proyectabilidad sin pérdida (`:lost []`)** para cada primitiva base hacia los estándares de representación, transversal y aspecto (Principio 2). Cualquier primitiva nueva que no proyecte limpio falla en el test del nivel superior.

**Evidencia real en el ecosistema y límite sano:**

- **`legos`** ya probó en producción el patrón «brick Polylith + carpeta semántica (`pkg.edn` + declaración `.clj` + SelfDoc con `does_not` + validación SHACL `L1…L19` + catálogo derivado del grafo)» en sus 20 legos (p. ej. `components/fs-edit/lego/`), pero hoy escribe ~75 líneas manuales de tripletas por lego y duplica `Piece`/`Port`/`DataType` aparte de `specIR` y `kimun`.
- **`kimun-plugin-specir`** es 100 % declarativo (4 paquetes: `onto`, `readers`, `views`, `cli`), pero hoy mezcla ese núcleo arquitectónico con aspectos de aplicación (`IFML`, `DesignTokens`, `SQL`, `OpenAPI`, `SARIF`).
- **Límite sano contra burocracia:** la capa semántica completa (puertos, tipos, efectos, SelfDoc con `does_not`, test de contrato) aplica solo a **bricks de capacidad, servicio o frontera**; para **bricks internos chicos y puros** (`base`, `errors`, `out`, `trees`) basta el manifiesto liviano (`:id`, `:ring`, `:kind`, `:requires`, `:provides`, `:doc`).

---

## 3. Validaciones estáticas y «clases» en Clojure por encima de `poly`

### 3.1 Qué cubre `poly check` y qué NO cubre

- **Sí cubre:** encapsulamiento físico (error 101 si un componente requiere un namespace de implementación de otro saltándose `interface`), ausencia de ciclos entre componentes, prohibición de dependencias base→base o componente→base.
- **No cubre:** anillos `0–4`, opcionalidad ni fallbacks, contratos de comportamiento entre Clojure/Rust/Python, esquemas de entrada/salida, interfaz pública de ontologías (`pkg.edn`), presupuestos de tamaño/cohesión, escapes dinámicos (`requiring-resolve` / `lazy-call`), ni autodocumentación.

### 3.2 Los cuatro mecanismos de «clases» y compuertas estáticas

#### A. «Clases» de servicio → `defprotocol` + suite de conformidad compartida

Inventario real actual de `defprotocol` en todo el repo (**11 en total**):

| Componente | Protocolos actuales |
|---|---|
| `base` | `CanonicalHost` |
| `ports` | `Hasher`, `TextNormalizer`, `IdMinter`, `TextSegmenter`, `LazyMaps`, `Contributor`, `Executor` |
| `rdf` | `SemanticEngine` |
| `session` | `EngineStore` |
| `pkg` | `DerivedEngine` |

**Protocolos faltantes** en los bordes que queremos intercambiar entre implementación propia y pod/adaptador externo:

1. **`ParserPort`** — hoy [`components/ports/src/kimun/ports/treesitter.cljc`](../../../components/ports/src/kimun/ports/treesitter.cljc) expone funciones concretas sueltas (455 LOC), no un protocolo.
2. **`WorkspaceIO`** — contrato único de I/O (`read-range`, `list-files`, `grep`, `apply-edits` con `:expected-hash`, `merge3`, `diff/changes`, `record-activity!`), hoy disperso entre `ops/sdk/files`, `ops/sdk/grep`, `ops/edit`, `projection/write` y `ops/activity`.
3. **`LanguageReader`** — contrato uniforme para lectores de archivo/lenguaje (Markdown, Clojure, YAML, Code, PDF y futuros opcionales como Org o Acme).
4. **`CapabilityProvider`** — contrato para que cada brick publique sus operaciones tipadas (`:name`, `:schema`, `:read-only?`, `:doc`, `:handler`) y `mcp` + `code-mode` las descubran sin hardcodear tablas.

Siguiendo el patrón que ya existe para `DerivedEngine` en [`components/pkg/src/kimun/pkg/contracts.cljc`](../../../components/pkg/src/kimun/pkg/contracts.cljc), cada protocolo debe venir acompañado de una **suite de conformidad reutilizable**: cualquier brick nuevo (Clojure, pod Rust o adaptador Python) que declare `:implements ProtocoloX` corre exactamente contra esos tests.

#### B. «Clases» de valor / frontera → esquema declarativo único

Hoy la validación de datos de frontera está repetida a mano con helpers locales (`non-blank-str?`, `int-opt`, `bool-opt`, `obj`) en [`manifest.cljc`](../../../components/pkg/src/kimun/pkg/manifest.cljc), [`grep.cljc`](../../../components/ops/src/kimun/ops/sdk/grep.cljc) y [`mcp.cljc`](../../../bases/mcp/src/kimun/mcp/mcp.cljc).

- **Dentro del grafo (hechos `(R A B)`):** **SHACL** (ya implementado).
- **En fronteras de brick / pod / MCP / Code Mode:** **un único esquema EDN declarativo** (p. ej. Malli —Clojure puro compatible con Babashka— o un mini-descriptor propio en `base`; ver `D8`). De esa sola definición se derivan:
  1. Validación en runtime al cruzar la frontera.
  2. JSON Schema de las herramientas MCP.
  3. Firmas, tipos y ejemplos del catálogo de Code Mode S-expr.
  4. Generadores de pruebas automáticas con `clojure.test.check` (ya pinado en [`versions.edn`](../../../versions.edn)) y chequeo estático de conexiones `out` → `in` entre bricks.

#### C. Reglas estáticas nuevas en `bb lint` ([`scripts/check_rings.clj`](../../../scripts/check_rings.clj) + [`governance.cljc`](../../../components/pkg/src/kimun/pkg/governance.cljc))

| ID | Regla estática | Qué evita |
|---|---|---|
| **L1** | **Encapsulamiento `interface.*` directo en Babashka** | Hoy `bb lint` NO valida que un componente solo requiera `kimun.<otro>.interface.*`; un error 101 pasa `bb test` en verde hasta que alguien corre `poly check` en JVM. |
| **L2** | **Manifiesto como única fuente de verdad** | Eliminar las tablas hardcodeadas (`kernel-modules`, `libs`, `lib-deps`, `external-libs`) de `check_rings.clj` y leerlas desde los manifiestos de cada brick (incluyendo `pods/` y `adapters/`). |
| **L3** | **«Error 101» de ontologías** | `check-packages` ([`check_rings.clj#L366-L409`](../../../scripts/check_rings.clj#L366-L409)) ya valida `:ring`, monotonía de `:requires`, `:provides` permitidos por anillo y `:quarantine?`/`:retire-when`; falta validar que los términos/formas *referenciados* existan en `:provides` de paquetes listados en `:requires` (como pide [`taxonomia-de-ontologias/README.md`](../../../desk/drawer/plans/taxonomia-de-ontologias/README.md)). |
| **L4** | **Aislamiento de bricks opcionales** | Prohibir que un brick `:core` dependa de uno `:optional? true`, y exigir test de comportamiento degradado cuando falta el pod/adaptador. |
| **L5** | **Trinquete de cohesión/tamaño** | Presupuesto estático de LOC / cantidad de sub-interfaces por brick (p. ej. alerta/bloqueo configurable en `:governance`) para que no vuelva a crecer un mega-componente como `ops`. |
| **L6** | **Control de escapes dinámicos** | Auditar y acotar `requiring-resolve` / `lazy-call` (símbolos o strings citados) a puntos declarados explícitamente. |
| **L7** | **Auto-validación con [`kimun/architecture.clj`](../../../kimun/architecture.clj)** | Correr el propio grafo de arquitectura + sus formas SHACL como gate de `bb lint`, fallando ante namespaces sin anillo o tipos rotos. |
| **L8** | **Análisis estático Clojure (`clj-kondo`)** | Hoy no existe `.clj-kondo/` ni corre análisis estático de aridades, símbolos indefinidos, imports muertos o hooks para el DSL `specir.core` en `bb lint`. |

#### D. Verificación formal (`bb lean`)

Mantener Lean 4 estrictamente acotado al **Anillo 0** y propiedades deterministas de compilación / equivalencia incremental (`formal/lean/`). Nunca exigir pruebas Lean a bricks opcionales de Anillos 2–4 salvo cuando se agregue un invariante estructural nuevo.

---

## 4. Auditoría de brechas: dónde NO cumplimos hoy y qué cambiar

| # | Brecha detectada | Evidencia exacta en el repo | Cambio concreto requerido |
|---|---|---|---|
| **1** | **`ops` es un monolito (9.132 LOC, 21,6 % de `components/`)** | 47 archivos, 19 archivos de interfaz (`17` en `interface/` + `2` en `interface/sdk/`). Top archivos: `sdk.cljc` (1.559), `plugins.cljc` (1.031), `declare.cljc` (792), `activity.cljc` (757), `sdk/catalog.cljc` (513), `detector.cljc` (513), `workspace.cljc` (507), `sdk/corpus.cljc` (442), `doctor.cljc` (436), `vocab.cljc` (320), `sdk/graph.cljc` (243), `ingest.cljc` (222), `edit.cljc` (214), `sdk/grep.cljc` (214), `pkg.cljc` (158), `sdk/files.cljc` (65), `pod.cljc` (24). | Partir `ops` en bricks Polylith con responsabilidad única: `workspace-io` (`activity` + `edit` + `grep` + `files` detrás de `WorkspaceIO`), `detector`, `doctor`, `runtime` (`plugins` + `workspace` + `pod`), `sdk` (composición fina sobre los anteriores) y `ops-declare`/`ops-pkg`/`ops-ingest`. |
| **2** | **Un solo proyecto Polylith acopla todo** | [`projects/kimun/deps.edn`](../../../projects/kimun/deps.edn) mete los 30 componentes + las 3 bases juntos. Además [`19-polylith.md`](../19-polylith.md) sigue listando 29 componentes (falta `pdf`). | Separar bricks `:core` de opcionales y definir proyectos/perfiles Polylith por ensamblado (`core`, `cli`, `http`, `mcp`, `full`, más los packages consumidores `specir`, `deskops`, `legos`, `tutor-apoe`). Actualizar `19-polylith.md`. |
| **3** | **[`kimun/architecture.clj`](../../../kimun/architecture.clj) está desfasado** | `RingZeroNamespace` matchea `^\(ns kimun\.kernel\.` (ya no existe); `ring-of` no reconoce los componentes `lib` migrados (`kimun.declare.*`, `kimun.models.*`, `kimun.rdf.*`, etc.) y los manda a `'module.other`. | Actualizar `RingZeroNamespace` y `ring-of` para leer los prefijos/manifiestos reales de Polylith y activar **L7** en `bb lint`. |
| **4** | **Deuda y cobertura incompleta en [`scripts/check_rings.clj`](../../../scripts/check_rings.clj)** | `component-prefixes` (L162–171) lista solo 8 de las 17 libs (`links`, `yaml`, `scxml`, `clojure`, `typing`, `notation`, `code`, `pdf`); aunque `module-of` cae al set `libs` para el anillo, el faltante afecta la clave de `external-libs`. Además `external-libs` duplica prefijos muertos `kimun.kernel.*` / `kimun.lib.*`, falta **L1** (`interface.*`) y falta el chequeo de términos referenciados (**L3**). | Completar `component-prefixes` + agregar **L1** (`T1a`), limpiar prefijos legacy, migrar tablas a manifiestos (**L2**, `T2`) y unificar reglas de paquetes con `governance.cljc` (**L3**). |
| **5** | **`ports` mezcla protocolos de Anillo 0 con implementaciones concretas** | En `components/ports/src/kimun/ports/` conviven protocolos puros (`core.cljc` 71 LOC, `contributor.cljc` 41 LOC, `exec.cljc` 14 LOC) con implementaciones concretas de OS/pods (`treesitter.cljc` 455 LOC, `datalevin.cljc` 257 LOC, `git.cljc` 176 LOC). | Dejar en `ports` (Anillo 0) **únicamente `defprotocol`s y contratos puros**. Mover las implementaciones a bricks adaptadores de anillo externo (`port-treesitter`, `port-datalevin`, `port-git`). |
| **6** | **`mcp`, `code-mode` y `sdk/catalog` duplican catálogos** | [`bases/mcp/src/kimun/mcp/mcp.cljc`](../../../bases/mcp/src/kimun/mcp/mcp.cljc) **ya expone** Code Mode S-expr (`kimun_code_catalog` L97, `kimun_code_eval` L101, `kimun_eval` L168, `kimun_eval_write` `:read-only false` L173, `kimun_sexpr_catalog` L178) junto con el resto de sus **46 tools** hardcodeadas sobre `argv` del CLI. [`components/code-mode/src/kimun/code_mode/code_mode.cljc`](../../../components/code-mode/src/kimun/code_mode/code_mode.cljc) hardcodea **11 funciones** read-only aparte, y [`components/ops/src/kimun/ops/sdk/catalog.cljc`](../../../components/ops/src/kimun/ops/sdk/catalog.cljc) mantiene un tercer catálogo (513 LOC). | Colapsar los **3 catálogos en 1** derivado de los bricks montados (`CapabilityProvider`) y mantener gobierno unificado (`read-only` por defecto; escrituras solo vía `activity/record-write!`). |
| **7** | **Interfaces Polylith inconsistentes y archivos monolíticos** | 3 componentes usan solo `interface.cljc` plana (`clojure`, `scxml`, `yaml`); 4 mezclan ambos estilos (`code`, `links`, `notation`, `typing`); 23 usan solo `interface/*.cljc`. Archivos gigantes: `declare.cljc` (**2.131 LOC**) y `query/datalog.cljc` (**1.817 LOC**). | Fijar una convención única de interfaz (`D2`) y descomponer `declare.cljc` (parser/macros/evaluador/validación) y acotar `query/datalog.cljc` (`D7`). |

---

## 5. Evaluación de mantenimiento: qué mover a pods Rust, qué a Clojure/CLIs y qué dejar igual

Criterio: **mover código solo cuando reduce mantenimiento real o elimina un cuello de botella medible** (RAM/CPU/OOM), sin romper portabilidad, determinismo ni homoiconicidad.

### 5.1 Matriz de evaluación por pieza

| Pieza actual | LOC | Destino recomendado | Por qué / retorno | Costo / riesgo |
|---|---|---|---|---|
| `ops/sdk/grep.cljc` + `repo-file-list` | 214 + ~20 | **Pod Rust** (`ignore` + `grep-searcher` + `grep-regex`, crates de `ripgrep`) | Reemplaza scan secuencial con `slurp` en Babashka; regala `.gitignore`, detección de binarios y paralelismo 50–100× más rápido con menos código propio | Bajo: ya compilamos Rust en 5 plataformas para `pods/treesitter` |
| Proyección CST → `{:sections :tables :symbols :anchors}` (parte pesada de `markdown` + `code`) | Parte de 1.679 + 954 | **Dentro de `pod-kimun-treesitter` (Rust)** | Camina `tree_sitter::Tree` en memoria nativa y devuelve el outline compacto en vez de serializar MB de CST JSON por pipe bencode → baja presión de RAM (`memcap 3`) y acelera `declare read` | Medio: exige preservar igualdad de contrato verificada por `bb oracle` y tests de anclas |
| `projection/merge.cljc` (merge 3-way) + `ops/edit.cljc` (edición por spans) | 151 + 214 | **Opción A (cero Rust extra):** `git merge-file` para merge. **Opción B:** `pod-kimun-io` en Rust con `imara-diff`/`diffy` + aplicación UTF-8 segura de múltiples byte-spans tree-sitter | Elimina algoritmos artesanales de merge/edición por líneas; spans por byte-offset son más precisos que fallbacks fuzzy `{:old :new}` | Bajo (Opción A) / Medio (Opción B, ver `D6`) |
| `declare/authoring.cljc` (edición de `.clj`) | 684 | **Librería embebida en Babashka: `rewrite-clj`** | Cero dependencias externas (ya viene en `bb`); edita `kimun/*.clj` preservando comentarios, formato y posiciones exactas | Bajo |
| `query/datalog.cljc` (motor Datalog in-memory) | **1.817** | **Acotar + delegar a pod `huahaiy/datalevin`** (o evaluar `datascript` en `bb`) | 2.º archivo más grande del repo; duplica capacidades del pod Datalevin ya pinado en [`versions.edn`](../../../versions.edn) | Medio: hay que fijar el subconjunto mínimo de Anillo 0 (`D7`) |
| Validadores manuales en `manifest.cljc`, `grep.cljc`, `mcp.cljc` | Varios cientos | **Esquema declarativo único (`malli` o mini-schema en `base`)** | Una sola definición alimenta validación runtime, JSON Schema de MCP y catálogo Code Mode | Bajo (ver `D8`) |
| `adapters/semantic` (`rdflib`, `owlrl`, `pyshacl`, `pyoxigraph`) | 505 (Python) | **Mantener en Python (NO mover a Rust hoy)** | `oxigraph` existe en Rust, pero **no hay equivalente Rust maduro para `pyshacl` ni `owlrl`**; partirlo duplicaría adaptadores | Alto si se parte prematuramente |
| `adapters/pdf` (PyMuPDF / `pdftotext`) | 114 (Python) | **Mantener en Python** | Wrapper mínimo sobre librerías maduras; costo de mantenimiento despreciable | Nulo |
| `adapters/embeddings` (`fastembed`) | 138 (Python) | **Mantener en Python** | Wrapper mínimo opcional; ya degradable (`KIMUN_EMBEDDINGS=0`) | Nulo |
| `base`, `graph`, `trees`, `anchoring`, `support`, `action`, `declare` (`sci`), `models/projection`, `scxml`, `pkg` y todas las ontologías | Núcleo + paquetes | **Mantener sí o sí en Clojure puro** | Es el diferencial irreemplazable de kimun (homoiconicidad, `(R A B)`, anclas/sostén, proyecciones declaradas) | No negociable |

### 5.2 Nota sobre integraciones externas evaluadas (`ast-grep`, `LSP`, Emacs/LispM)

- **`Emacs` / `LispMachineLab`:** **no debe ser brick base de I/O.** Mete un runtime pesado, single-threaded, estado mutable en RAM (locks `.#archivo`, sincronía buffer↔disco), cuarto lenguaje (Elisp) y empaquetado hostil en `bb release`, sin reemplazar `tree-sitter`, `git` ni `adapters/semantic`. El patrón que sí vale robarle es el **staging en memoria / buffers calientes** (en Clojure sobre `session`, haciendo flush atómico único vía `activity/record-write!`). Emacs solo tendría sentido como brick **opcional externo** (`:kind :adapter`) si un proyecto concreto exige parseo fiel de **Org-mode** (`org-element`) o integración con una sesión viva de Emacs del usuario.
- **`ast-grep` (`sg --json`):** buen candidato a brick opcional de Anillo 3 detrás de `WorkspaceIO` para búsqueda/reescritura estructural multi-lenguaje sin escribir reglas propias por lenguaje.
- **`LSP`:** mejor que usar Emacs como puente para inteligencia semántica de código (definiciones, referencias, tipos, rename). Encaja como brick opcional de Anillo 3 detrás de `LanguageReader`/`SymbolResolver`.

---

## 6. Hoja de ruta propuesta por cortes

Orden sugerido de mayor retorno estructural a menor (desglose ejecutable y pruebas en [`desk/drawer/plans/polylith-bricks-y-repl/README.md`](../../../desk/drawer/plans/polylith-bricks-y-repl/README.md); sin abrir tareas en el board hasta cerrar `D1`–`D9`, salvo `T1`):

1. **Corte 1 — Manifiesto único + `bb lint` endurecido**
   - Aprobar formato de manifiesto (`D1`) y convención de interfaz (`D2`).
   - Implementar en `check_rings.clj`: **L1** (`interface.*`), limpieza de prefijos legacy, **L2** (leer tablas desde manifiestos), **L3** (error 101 de ontologías), **L7** (arreglar y ejecutar `kimun/architecture.clj`) y **L8** (`clj-kondo`).
   - Actualizar `docs/v2/19-polylith.md` al estado real.
2. **Corte 2 — Protocolos limpios en `ports` + partición de `ops`**
   - Dejar `ports` (Anillo 0) solo con `defprotocol`s; mover implementaciones (`treesitter`, `datalevin`, `git`) a bricks adaptadores.
   - Introducir `ParserPort`, `WorkspaceIO`, `LanguageReader`, `CapabilityProvider` con suites de conformidad en `pkg.contracts`.
   - Partir `ops` (9.132 LOC) en bricks cohesivos (`D4`) y activar **L4**/**L5**/**L6**.
3. **Corte 3 — Catálogo unificado + `mcp` con Code Mode S-expr + perfiles Polylith**
   - Unificar `sdk/catalog`, `code-mode` y `bases/mcp` sobre `CapabilityProvider` + esquema declarativo único (`D8`).
   - Exponer Code Mode S-expr en `bases/mcp` (`D5`), derivando herramientas de los bricks montados en el proyecto.
   - Definir proyectos Polylith por ensamblado (`core`, `cli`, `http`, `mcp`, `full`).
4. **Corte 4 — Descarga de mantenimiento imperativo**
   - Adoptar `rewrite-clj` para edición de `kimun/*.clj`.
   - Decidir y ejecutar `D6` (pod Rust ampliado vs. dos pods) para `grep` (`ripgrep`), proyección CST in-pod y edición por spans / merge (`git merge-file` o Rust).
   - Acotar `query/datalog.cljc` frente a `datalevin` (`D7`).

---

## 7. Decisiones fijadas (`D1`–`D9`, resueltas el 2026-12-19 tras concilio)

| ID | Decisión | Elección fijada | Motivo / impacto |
|---|---|---|---|
| **D1** | Formato de manifiesto | **(b)** `brick.edn` para código/pods/adaptadores y `pkg.edn` solo para ontologías/datos, con lector común | Evita mezclar campos vacíos entre código y ontologías y respeta el esquema actual de `pkg.edn` |
| **D2** | Convención única de interfaces Polylith | **(b)** `interface.cljc` plana para bricks de 1 módulo, `interface/<sub>.cljc` para multimódulo | Elimina los 4 bricks mixtos (`code`, `links`, `notation`, `typing`) sin generar churn innecesario en los 3 bricks chicos |
| **D3** | Frontera del núcleo estricto (**Principio 9**) | **`projects/core` = `base`, `ports` (solo protocolos), `graph`, `trees`, `anchoring` y `specir.core`** (macros/DSL sobre `graph`) | Fuera del core: `declare` (5.666 LOC; hoy acopla `analysis → views`), `pkg` (`rdf → typing`), `query`, `support`, `action`, `projection`, `session`, `models`, `rdf` |
| **D4** | Partición de `ops` (9.132 LOC, 47 archivos `src/`) y dueño de `WorkspaceIO` | **1 brick por tarea/commit:** hojas primero (`workspace-io`, `detector`, `doctor`), luego `runtime` (`plugins`+`workspace`+`pod`), `sdk` al final. `WorkspaceIO` nace delegando a `rg` + `git merge-file` | Elimina el mayor monolito con riesgo acotado y fija el contrato para `legos`, `mcp` y `deskops` |
| **D5** | Alcance de Code Mode S-expr en `bases/mcp` | **(b)** Read-only por defecto + escrituras explícitas solo vía `activity/record-write!`, colapsando los 3 catálogos en 1 (`CapabilityProvider`) | Mantiene la dirección actual (`kimun_eval_write` ya es `:read-only false`) y elimina duplicación |
| **D6** | Topología de pods Rust | **(b)** Dos pods separados: `pod-kimun-treesitter` (estable en 5 plataformas) + `pod-kimun-io` opcional solo si `bb budget` prueba que `rg` + `git merge-file` no alcanza | Protege la matriz de release estable de `treesitter` |
| **D7** | Destino de `query/datalog.cljc` (1.817 LOC) | **(a)** Congelar subconjunto mínimo in-memory (queries usadas por `support`/`action`) y delegar lo pesado a `datalevin` (`1.2.11`). Descartar `datascript` | Recorta mantenimiento sin meter un tercer motor Datalog |
| **D8** | Librería de esquemas de frontera («clases de valor») | **(b)** Mini-validador EDN declarativo en `base` (cero dependencias nuevas; proyectable a JSON Schema MCP, `specir.core` y generadores `clojure.test.check`) | Verificado: `malli` **no** está en el classpath de Babashka (`bb -e '(require (quote malli.core))'`) |
| **D9** | Conjunto cerrado de primitivas de `specir.core` (Anillo 1) | ~10 primitivas viviendo en este repo (`class`/`extends`, `interface`, `brick`/`piece`, `port` `in`/`out`, `datatype`/`field`, `effect`, `constraint`, `anchor`/`doc`), con prueba `:lost []` obligatoria hacia RDF/SHACL en el primer corte | PROV-O/ODRL/Acme se suman al montar cada paquete de ontología; sin auto-importación ni dependencia de repo externo |

---

## 8. Por qué Lisp (flavour Clojure), cuánto jugo le sacamos hoy y estrategia de tipos

### 8.1 Por qué Lisp y por qué Clojure (y dónde NO gana)

- **Por qué Lisp:** homoiconicidad real (los hechos `(R A B)`, el DSL declarativo `specir.core`, los hooks, las recetas `generated` y el Code Mode S-expr comparten lector, AST y evaluador), símbolos y keywords con namespace como ciudadanos de primera clase (vs. aplanar todo a strings en JSON/Python/JS) y torre de abstracciones barata (Principio 9) sin escribir compiladores nuevos por capa.
- **Por qué Clojure (frente a Common Lisp, Scheme o Elisp):**
  - Inmutabilidad y estructuras persistentes por defecto (`db` como valor hasheable, diffable, testeable y revertible sin mutación oculta).
  - `EDN` nativo con mapas, vectores y sets literales (manifiestos, formas SHACL, descriptores de puertos/tipos, envelopes).
  - Polimorfismo abierto (`defprotocol` / `defmulti`) sin jerarquías rígidas de clases, alineado con los múltiples ejes del Principio 5.
  - **`sci` + Babashka:** evaluación sandboxeada en el mismo lenguaje para `kimun/*.clj`, hooks y Code Mode S-expr; arranque rápido de CLI sin JVM en runtime; pods por bencode para Rust/Datalevin; y librerías embebidas (`babashka.cli`, `cheshire`, `clj-yaml`, `http-kit`, `rewrite-clj`).
  - `poly` y REPL vivo para operar todo el workspace como una sola pieza.
- **Costo honesto (dónde NO gana Clojure):** ecosistema nativo, semántico y ML más chico que Python y Rust (por eso pods Rust y adaptadores Python detrás de protocolos); ausencia de tipado estático de compilador; fricciones de `sci`/Babashka frente a Clojure JVM (límites de memoria como `memcap 3`, librerías JVM incompatibles); y menor adopción masiva externa.

### 8.2 Auditoría: ¿le estamos sacando el jugo hoy?

- **Dónde sí:** grafo inmutable + SHA-256 canónico + `bb oracle` + Lean 4; `sci` + Babashka + pods; `EDN` y el patrón de `legos` donde el registry del agente se deriva del grafo.
- **Dónde no (mediciones al 2026-12-19):**
  - **Polimorfismo subutilizado:** en **48.286 LOC** de Clojure solo hay **11 `defprotocol`s y 0 `defmulti` reales** en `components/*/src` y `bases/*/src` (frente a **72 `defmacro`** y cadenas largas de `cond`/`case` en `ops`, `declare.cljc`, `models/` y `languages/doc.cljc`).
  - **Homoiconicidad desaprovechada en superficies:** 4 tablas manuales paralelas (`mcp.cljc`, `code_mode.cljc`, `sdk/catalog.cljc`, `check_rings.clj`) y tripletas escritas una por una en `legos` (~75 líneas en `fs-edit.clj`).
  - **Cero tooling estático estándar de Clojure:** `0` usos de `clojure.spec`/`malli` en el código productivo y **sin `.clj-kondo/`** ni chequeo `clj-kondo` en `bb lint`.
  - **Motores imperativos a mano en Babashka:** `grep.cljc`, `merge.cljc`, `query/datalog.cljc` (1.817 LOC) y `authoring.cljc` sin aprovechar `rewrite-clj` embebido en `bb`.

### 8.3 Estrategia de tipos: «paredes tipadas, interior dinámico»

Declarar tipos estáticos **sí paga**, pero en las **fronteras** de los bricks, no forzando anotaciones dentro de cada función:

| Capa | Mecanismo | Qué aporta |
|---|---|---|
| **Paredes (fronteras de brick, pods, MCP, Code Mode)** | Tipos declarativos estrictos (`specir.core` + mini-validador EDN en `base`, `D8`; `malli` no está en el classpath de `bb`) | Chequeo estático de conexiones (`out` → `in` y `:implements`), validación en frontera, JSON Schema de MCP, firmas de Code Mode y generadores `clojure.test.check` |
| **Código Clojure** | `clj-kondo` (**L8**) + `poly check` + `bb lint` | Aridades, símbolos indefinidos, imports muertos, hooks para `specir.core`, encapsulamiento `interface.*` y dirección de capas |
| **Grafo de conocimiento `(R A B)`** | SHACL | Tipado abierto multi-eje (Principio 5) |
| **Interior de cada brick** | Clojure idiomático sin anotaciones burocráticas | Conserva velocidad de desarrollo y datos abiertos |

**Qué evitar explícitamente:** no adoptar `Typed Clojure` (pesado e incompatible con Babashka) ni construir un type-checker Hindley-Milner propio sobre `sci`.

---

## 9. Los 4 niveles de abstracción, puentes entre ontologías y el REPL como sala de control

### 9.1 Los cuatro niveles de abstracción del conocimiento

La torre de **código/bricks** del Principio 9 (`§2.1`) opera sobre cuatro niveles de **abstracción del conocimiento**:

```text
Nivel 3 — Grafo de conocimiento curado + cortes transversales (slices) por dimensión
          (filtrar por ejes/ontologías: «solo ingredientes», «solo lo que explica
           la ontología X», «solo el conocimiento de alto nivel de un programa»,
           invariante entre Python, TypeScript o Clojure — antes de inferir/verificar)
    ▲
Nivel 2 — Proposiciones (R A B) en alguna ontología
          (hechos observados y declarados en bruto, con procedencia y anclas)
    ▲
Nivel 1 — AST estructural direccionable
          (árbol de partes y huellas: tree-sitter / parsers; contrato trees/language)
    ▲
Nivel 0 — Texto / bytes
          (archivos afuera tal como existen: Python, TS, Clojure, Markdown, YAML, PDF)
```

*(Encima de ese Nivel 3 curado —como capas adicionales y opcionales— operan la **inferencia** con OWL y la **verificación/juicio** con SHACL.)*

- Un mismo programa en Python, TypeScript o Clojure difiere en Niveles 0 y 1 y emite detalles propios en Nivel 2, pero **converge en la misma transversal de alto nivel en Nivel 3** (arquitectura, contratos, entidades, flujos, reglas).
- En ese nivel, `:lost` deja de ser un «error» de transpilación: nombra explícitamente las **dimensiones que quedaron fuera del corte elegido**.
- Alinea tres principios ya vigentes: **Principio 5** (múltiples ejes independientes), **Principio 8** (siempre se consulta una transversal acotada, nunca se contempla el grafo entero) y **Principio 9** (cada nivel abstrae el anterior sin monolitizar capas).

### 9.2 Puentes entre ontologías (`def-bridge`) y recuperación de `:lost`

Dos ontologías no proyectan automáticamente una en la otra porque **no existe una única proyección natural** (Principio 2: *lo fijan reglas*). Por ejemplo, pasar de `onto.bpmn` a `onto.sql` admite al menos dos esquemas válidos distintos (esquema de ejecución/estado del proceso vs. tablas de negocio por `DataObject` — y en el segundo caso suele requerir cruzar además con la transversal de dominio/datos de la empresa para atributos y tipos).

Se necesitan **tres piezas**: `onto.bpmn`, `onto.sql` y un **brick puente (`proj.bpmn->sql`)** que declara el cruce y mantiene desacopladas ambas ontologías.

- **Qué existe hoy:** el contrato genérico de Anillo 3 en [`components/pkg/src/kimun/pkg/contracts.cljc`](../../../components/pkg/src/kimun/pkg/contracts.cljc) (`{:id :requires-ontologies :rules :keeps :project :read-back :check-roundtrip}` y envelope `{:data :projection :lost :looked :empty-reason}`), `def-projection`, `(generated …)` y notaciones EDN.
- **Qué falta:** un vocabulario declarativo de primera clase **`def-bridge`** —especializando **`def-projection`** (`components/pkg/src/kimun/pkg/contracts.cljc`) con `:from`, `:to` y reglas de mapeo entre clases/relaciones, sin inventar un motor paralelo— que:
  1. calcule **`:lost` automáticamente** por diferencia (todo término o relación del subgrafo origen que ninguna regla del puente tocó), y
  2. emita proposiciones `:calculated` en el espacio destino para validarlas directo contra las formas SHACL de la ontología destino.

**Recuperación de `:lost` según su origen:**

| Tipo de `:lost` | Estrategia de recuperación |
|---|---|
| **Azúcar / formato / código manual** | No regenerar el archivo entero: preservar opacos y editar por byte-spans / `rewrite-clj` / merge 3-way (o separar `*.generated.*`). |
| **Semántica útil no modelada** | Usar `:lost` como backlog concreto: ampliar ontología/regla del lector y del puente (`:lost` → `:keeps`). |
| **Lógica imperativa (cuerpos de función)** | No ontologizar cada línea (evita explosión de RAM, pérdida de decidibilidad e IR de compilador universal): mantener el cuerpo detrás del ancla `(at …)`, elevar flujos a SCXML y validar equivalencia mediante oráculo comportamental + propuesta `:proposed`. |
| **Brecha de runtime / plataforma** | Política explícita declarada en el proyector (p. ej. `xsd:decimal` → `string` o `BigDecimal` en TS). |

**Por qué un LLM puede proponer puentes de forma acotada y segura:** recibe solo las dos ontologías cerradas (con `rdfs:comment` y shapes SHACL) y la intención del corte, y devuelve un `def-bridge` marcado como **`:how :proposed`** (Principio 6). `kimun` lo juzga mecánicamente (**L3** para términos existentes, **SHACL destino** para validez, **`:lost` automático** para cobertura y parser destino para sintaxis). Una vez aprobado por el humano, corre determinísticamente sin volver a llamar al LLM.

### 9.3 Programar en el REPL como sala de control compartida humano–agente

Con los 4 niveles vivos y `def-bridge`, el REPL deja de ser solo un evaluador de funciones de un lenguaje y pasa a ser la **sala de control compartida entre humano y agentes**:

1. **Consultar la transversal (Nivel 3)** en vez de pegar decenas de archivos crudos en un prompt.
2. **Declarar intención y juzgar en memoria (`what-if`)** sobre el valor inmutable `db` en `specir.core` / ontologías, corriendo SHACL y `doctor` antes de tocar disco.
3. **Proyectar todo lo derivable** (esquemas SQL, interfaces TS/Clojure, esqueletos de brick, catálogos MCP/Code Mode, tests de contrato) y pedir al LLM solo los puentes (`def-bridge` `:proposed`) que falten.
4. **Implementar solo el núcleo imperativo que quedó en `:lost`**, anclado con `(at …)`, con escrituras revertibles vía `activity/record-write!` y actualización incremental del grafo.

- **Frontera sana (conexión con `LispMachineLab`):** recupera el REPL vivo compartido en S-expressions (humano en terminal/editor, agente por `bases/mcp` Code Mode S-expr o `legos`) sin acoplar el sistema a Emacs. No reemplaza debuggers, profilers ni hot-reload nativos de Python, TypeScript, Rust o el navegador.
- **Las 4 piezas concretas para uso diario:**
  1. Sesión residente rápida e incremental (`session` + `detector` + `apply-incremental-files!`).
  2. Sintaxis limpia en el REPL (`specir.core` + `def-bridge`).
  3. Borrador `what-if` en memoria sobre `db` inmutable (extendiendo `(proposals)`, `accept-proposal`, `dismiss-proposal` y `preview` ya existentes en `action`/`session`, sin crear store nuevo).
  4. Un solo catálogo/REPL para humano y agente (`bases/mcp` con Code Mode S-expr gobernado por efecto).
