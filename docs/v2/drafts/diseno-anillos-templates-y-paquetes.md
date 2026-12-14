# Anillos del dato-grafo, templates por anillo, lógica de paquetes y resolución por ámbito

> Borrador de diseño (2026-12-01). Parte de [principios.md](../principios.md), [diseno-kernel-en-modulos.md](diseno-kernel-en-modulos.md), [diseno-modelo-semantico-del-grafo.md](diseno-modelo-semantico-del-grafo.md) y [check_rings.clj](../../../scripts/check_rings.clj). Formaliza cómo se organizan los formatos de dato-grafo como anillos concéntricos, qué contrato y template cumple cada anillo, cómo se empaquetan y resuelven las dependencias, y cómo se resuelven namespaces y prefijos sin choques globales.

---

## 1. Los cinco anillos del dato-grafo (Anillos 0–4)

`scripts/check_rings.clj` ya impone anillos de **dependencia de código** (`kernel` → `lib` → `legacy` → `ops` → `face`). Este documento aplica la misma disciplina concéntrica a los **formatos de dato-grafo**: no son representaciones equivalentes ni una malla `N×N` de traductores, sino capas alrededor de un único núcleo canónico.

```text
+-------------------------------------------------------------------------+
| ANILLO 4: Caras y Cuarentena (I/O, UX, migración)                       |
|   CLI · MCP · HTTP · kimun-web · kimun.legacy.* · migradores SLDB       |
|  +-------------------------------------------------------------------+  |
|  | ANILLO 3: Proyecciones de dominio y lenguajes (con :lost)         |  |
|  |   Views · {:nodes :edges}/node-link · SpecIR/Notations            |  |
|  |   Modelos de documento (lib.models) · Anclas (lib.markdown/clj)   |  |
|  |  +-------------------------------------------------------------+  |  |
|  |  | ANILLO 2: Motores e índices derivados (sin autoridad)       |  |  |
|  |  |   Datalog / Datalevin (EAV, LMDB)                           |  |  |
|  |  |   RDF / TriG / N-Quads + rdflib / OWL-RL / pySHACL / SPARQL |  |  |
|  |  |  +-------------------------------------------------------+  |  |  |
|  |  |  | ANILLO 1: Gramática nativa y ontologías (en disco)    |  |  |  |
|  |  |  |   Clojure (R A B) · kimun/*.clj · vocab/*.clj         |  |  |  |
|  |  |  |   Formas SHACL · Hooks declarados                     |  |  |  |
|  |  |  |  +-------------------------------------------------+  |  |  |  |
|  |  |  |  | ANILLO 0: Núcleo canónico (única verdad)        |  |  |  |  |
|  |  |  |  |   Grafo R/A/B inmutable (db/types/literal)      |  |  |  |  |
|  |  |  |  |   SHA-256 (canon/ref) · 7 node-kinds · :how/:by |  |  |  |  |
|  |  |  |  +-------------------------------------------------+  |  |  |  |
|  |  |  +-------------------------------------------------------+  |  |  |
|  |  +-------------------------------------------------------------+  |  |
|  +-------------------------------------------------------------------+  |
+-------------------------------------------------------------------------+
```

### Definición de cada anillo

- **Anillo 0 — Núcleo canónico (`R/A/B` en memoria):** `kimun.kernel.graph.{db,types,literal}`, `kimun.kernel.base.{ref,canon}`.
  - Un solo formato interno inmutable: proposiciones `(R A B)` en contexto con identidad por contenido SHA-256, 7 `node-kinds`, 4 `relation-kinds` (`:object`, `:datatype`, `:annotation`, `:property`) y procedencia (`:how`, `:by`, `:replaces`).
  - Cerrado a paquetes externos: cero I/O, cero `#?` (salvo `err.cljc`), cero `atom`/`ref` globales. No sabe de Turtle, YAML, JSON, Datalevin ni Markdown.

- **Anillo 1 — Gramática nativa y ontologías (única fuente de verdad en disco):** `kimun/*.clj`, `resources/kimun/vocab/*.clj`, formas SHACL y hooks declarados.
  - Expresa declaraciones en gramática Clojure `(R A B)` casi biyectiva con las operaciones del Anillo 0; el azúcar (`relation`, `type-of`, `def-type`, `def-hook`) se expande a proposiciones y descriptores del núcleo.
  - Todo vocabulario externo (Turtle/TriG/RDF-XML) compila a este anillo (`kimun.lib.rdf.vocab`), nunca directo al store.
  - **Nota de deuda:** hoy la evaluación Clojure hacia Anillo 0 está repartida entre `kimun.lib.declare.declare` y `kimun.lib.session.session` (duplicación de macros/entorno). Se unifican en una sola puerta de entrada al Anillo 0, dejando en `session` solo el estado vivo de sesión.

- **Anillo 2 — Motores e índices derivados (sin autoridad propia):**
  - **Datalog / Datalevin (EAV, LMDB):** `kimun.kernel.query.datalog` y `kimun.kernel.ports.datalevin`. Proyección tabular/relacional para consulta recursiva y persistencia rápida en LMDB. (Nota: aunque `query.datalog` vive en código en ring 0 para que `support` y `action` consulten sin I/O, como formato de dato-grafo es derivado del Anillo 0).
  - **RDF / Semantic Engine (TriG / N-Quads + adaptador Python):** `kimun.lib.rdf.{iri,turtle}` + `adapters/semantic/` (`rdflib`, `owlrl`, `pyshacl`, `pyoxigraph`). Proyección estándar para inferencia RL, validación SHACL, SPARQL e intercambio.
  - **Propiedad clave:** si se borra LMDB o se reinicia el adaptador semántico, no se pierde conocimiento; todo índice de Anillo 2 se reconstruye al 100 % desde Anillo 0.

- **Anillo 3 — Proyecciones de dominio y lenguajes (con `:lost` explícito):**
  - Vistas de consulta (`kimun.lib.views.views`), topología de análisis y `node-link` (`kimun.lib.views.model`, `kimun.lib.analysis.io`), notaciones y SpecIR YAML (`kimun.lib.notation.spec_export`), modelos de documento (`kimun.lib.models.*`) y lenguajes anclables bajo el contrato `kimun.kernel.trees.language` (`kimun.lib.markdown.*`, `kimun.lib.clojure.*`).
  - Todo artefacto de Anillo 3 declara sus reglas, qué conserva, qué pierde (`:lost`) y cómo se comprueba volviendo (Principio 2), además de `:looked` y `:empty-reason` cuando responde a consultas (Principio 8).

- **Anillo 4 — Caras y cuarentena:**
  - CLI (`kimun.face.cli.*`), MCP (`kimun.face.mcp`), HTTP (`kimun.face.http.*`) y `prototypes/kimun-web`. Solo invocan operaciones de `kimun.ops.*` y devuelven `ops.envelope`.
  - `kimun.legacy.*` y los migradores temporales desde formatos anteriores (como los exports antiguos de SLDB) viven aquí en cuarentena explícita (`:quarantine? true`) hasta ser reemplazados y retirados.

### Invariante central

**Las dependencias apuntan hacia adentro; hacia afuera se agrega propósito, velocidad o ergonomía declarando `:lost`.** Ningún anillo externo traduce directo a otro anillo externo (prohibida la malla `N×N`): todo intercambio entre formatos pasa por el Anillo 0 (o por Anillo 1 cuando entra a fuentes gobernadas).

---

## 2. Template, contrato y tests mínimos por anillo

Para evitar que cada formato o extensión invente convenciones distintas, cada anillo tiene un **contrato estructural** y un **conjunto mínimo de pruebas** que cualquier paquete o módulo en ese anillo debe satisfacer.

| Anillo | Qué vive ahí | Template / Contrato obligatorio | Tests mínimos exigidos |
|---|---|---|---|
| **0 — Núcleo** | `kernel.graph.*`, `kernel.base.*` (cerrado a paquetes) | Funciones puras sobre `db` inmutable; identidad SHA-256 por `canon`. | `bb oracle`: 0 diferencias y preservación de IDs existentes. |
| **1 — Gramática / Ontología** | Vocabularios (`vocab.*`), ontologías de dominio (`desk.*`, `sldb.*`), formas SHACL, hooks | `pkg.edn` (`:ring 1`, `:iri`, `:default-prefix`, `:sha256` o `:source-sha256`), contexto `.clj` determinista + caché `.edn` desechable opcional. | Carga en `db` sin relaciones no declaradas (`:graph/undeclared-relation`); doble compilación con idéntico SHA-256; si viene de RDF, isomorfismo salvo `:lost` catalogado. |
| **2 — Motor derivado** | Datalevin, adaptador RDF/SHACL/OWL/SPARQL, índices futuros | Protocolo con `sync!`, `query`, `verify`, `reset!`; función pura `db -> formato-motor` separada del puerto/proceso externo. **Actualización incremental** (desde 2026-12-09): un cambio de archivos se aplica como delta por archivo (`kimun.ops.plugins/apply-incremental-files!`, único dueño, lo hace cumplir `bb lint`); volver a reconstruir todo exige una razón explícita (ids renombrados, declaraciones cambiadas). | **Prueba de reconstrucción:** borrar/reiniciar estado del motor, re-proyectar desde `db` y verificar resultados idénticos. **Prueba de equivalencia incremental:** delta aplicado = reconstrucción (teorema en `formal/lean/Kimun/Incremental.lean`, puenteado a un test diferencial). **Prueba de trabajo:** editar un archivo no reconstruye lo que no cambió (test con contador) y `bb budget` lo mide sobre un desk. |
| **3 — Proyección / Lenguaje** | Vistas, `node-link`, SpecIR, modelos de documento, lenguajes `trees.language` | Descriptor `{:id :requires-ontologies :rules :keeps :project :read-back :check-roundtrip}` y salida uniforme `{:data :projection :lost :looked :empty-reason}`. | Determinismo (mismo `db` → mismos bytes), comportamiento seguro sobre grafo vacío (`:looked` + `:empty-reason`), `:lost` explícito y `check-roundtrip`. |
| **4 — Cara / Cuarentena** | CLI, MCP, HTTP, web, migradores (`legacy`, SLDB viejo) | Solo llama `kimun.ops.*`, retorna `ops.envelope`; si es migrador o compatibilidad temporal, exige `:quarantine? true` y `:retire-when`. | Contrato de `ops.envelope` (`ok`/`failure`), cero escrituras saltándose guardias de `ops`/hooks `:before-write`. |

### Generador por anillo (`kimun pkg new`)

La operación/comando `kimun pkg new --ring <1|2|3|4> <id>` crea el esqueleto mínimo conforme al template del anillo elegido: `pkg.edn`, el/los archivos Clojure iniciales con docstrings y contrato del anillo, y la batería mínima de pruebas que verifica invariantes del anillo antes de escribir lógica de negocio.

---

## 3. Lógica de paquetes (`pkg.edn`)

Un paquete es un directorio (empaquetado como recurso de Kimun, dentro del proyecto o fijado externamente) presidido por un manifiesto `pkg.edn`:

```clojure
{:id             'deskops/docs
 :ring           3
 :version        "0.1.0"
 :default-prefix "desk"
 :iri            "urn:kimun:pkg:deskops:docs:"   ;; obligatorio en ring 1; opcional en 2-4
 :requires       {'vocab/dcterms "1.0.0"
                  'vocab/prov    "1.0.0"
                  'deskops/onto  "0.1.0"}         ;; todo require debe cumplir ring <= :ring
 :provides       {:ontologies  []
                  :projections ['deskops/task-doc 'deskops/review-doc]
                  :languages   []
                  :hooks       ['deskops/validate-task]
                  :faces       []}
 :quarantine?    false                            ;; solo permitido en ring 4
 :sha256         "..."}                           ;; huella del contenido gobernado/compilado
```

### Reglas duras verificadas por `kimun pkg check` y `check_rings.clj`

1. **Monotonía de anillo:** un paquete en `:ring N` solo puede listar en `:requires` paquetes cuyo `:ring <= N`. Un paquete de Anillo 1 nunca puede depender de Anillo 2, 3 o 4, ni declarar I/O de caras.
2. **Orden topológico por anillo en arranque de sesión:** el cargador resuelve e inicializa estrictamente **Anillo 1 (ontologías y formas) → Anillo 2 (motores) → Anillo 3 (proyecciones, modelos y lenguajes) → Anillo 4 (caras)**. Esto garantiza por construcción que toda ontología está cargada y validada antes que cualquier plugin o proyección ([diseno-modelo-semantico-del-grafo.md §5.8](diseno-modelo-semantico-del-grafo.md#L300-L330)).
3. **Tres orígenes explícitos y carga perezosa (sin magia de red):**
   - **Bundled:** dentro de Kimun (los 18 vocabularios compilados en `resources/kimun/vocab/` y las proyecciones base pasan a declararse como paquetes oficiales de Anillo 1 y Anillo 3).
   - **Del proyecto:** `kimun/packages/*` versionados en git dentro del repositorio.
   - **Externos fijados:** declarados en `kimun.lock.edn` por path local o ref git fijado con su `sha256`. Nada se descarga implícitamente al evaluar declaraciones.
     El path se resuelve contra la raíz del proyecto y puede escaparla (`../`): un repo hermano se fija con una ruta relativa, y sus paquetes de Anillo 1 y 3 se cargan igual que los del proyecto (probado en `test/kimun/lib/pkg/locked_plugins_test.cljc`).
4. **Coherencia con las capacidades declaradas:** si un paquete en `:ring 1` intenta declarar `:faces`, o un paquete fuera de `:ring 4` marca `:quarantine? true`, `kimun pkg check` falla antes de cargar la sesión.

---

## 4. Resolución automática de namespaces por ámbito ("idioma activo")

Rechazar globalmente cualquier coincidencia de prefijos cortos entre dos paquetes activos es demasiado rígido: en la práctica, un archivo `.clj`, una vista o una consulta casi siempre hablan un idioma dominante y no mezclan múltiples vocabularios en la misma expresión. La regla separa **identidad canónica** (global, en Anillo 0) de **resolución léxica** (local, en el ámbito de lectura o consulta).

### 4.1 Identidad canónica global (adentro, Anillo 0)

Como ya establece `kimun.lib.rdf.iri`, en `kimun.kernel.graph.db` cada término y relación se identifica por su contexto completo (`vocab.dcterms/title`, `vocab.schema/title`, `deskops.onto/Tarea`) y su contexto lleva `:iri`. Los prefijos cortos (`dc`, `dcterms`, `desk`) **no existen en el grafo**.

### 4.2 Orden de resolución léxica local (Anillo 1 y consultas)

Al leer un archivo Clojure, evaluar en sesión REPL o compilar una consulta dentro de un ámbito (`ns` o mapa de contexto de consulta), cada símbolo en posición de relación, clase o término se resuelve automáticamente en cuatro pasos:

1. **Calificado explícito (`alias/x` o `ctx/x`):** si hay `/`, usa el alias local de `:require`; si no hay alias explícito en `:require`, consulta el `:default-prefix` entre los paquetes requeridos en ese ámbito.
2. **Idioma activo del ámbito (símbolo sin calificar `x`):** si el `ns` o la consulta declara `{:vocab <ctx>}` (o si vive dentro de un paquete que declara su ontología), busca primero en el contexto actual y luego en `<ctx>` (respetando además los nombres canónicos sin prefijo de `vocab.canon` definidos en la tarea de nombres canónicos).
3. **Resolución única en el alcance (`scope`):** si `x` no está en el contexto actual ni en el `:vocab` activo, pero existe en **exactamente uno** de los paquetes/vocabularios requeridos en ese archivo o consulta, se resuelve automáticamente sin exigir prefijo.
4. **Fallo solo por ambigüedad local real:** únicamente cuando en **ese mismo archivo o consulta** se mezclan dos idiomas que definen `x` y `x` se escribe sin prefijo y sin `:vocab` que desempate, la carga falla reportando los candidatos concretos (por ejemplo, `dcterms/title` vs `schema/title`) para que el autor califique o declare `:vocab`.

### 4.3 Colisiones de `:iri` y prefijos en exportación

- **Mismo `:iri` con mismo paquete/hash:** si dos plugins requieren `vocab.dcterms`, el resolver deduplica y carga el paquete una sola vez.
- **Mismo `:default-prefix` entre paquetes activos con distinto `:iri`:** no falla en `db`. En ámbitos separados cada archivo usa su propio idioma activo; si una serialización RDF conjunta (`kimun.lib.rdf.turtle`) reúne términos de ambos, asigna `@prefix` deterministas únicos (ej. `desk:`, `desk_2:`).
- **Único choque duro de `:iri`:** si dos paquetes distintos reclaman exactamente el mismo `:iri` e intentan definir el mismo término local con `:kind` incompatible (por ejemplo `:object` frente a `:datatype`).

### 4.4 Integración con `vocab.canon` y Principio 1

- **Compatibilidad con `vocab.canon` y `store-namespace`:** la resolución local convive con `vocab.canon` (términos universales sin prefijo unidos por `skos:exactMatch`/`skos:closeMatch`) y con referencias entre stores `ns:nombre` en `kimun.kernel.base.ref`. Si un símbolo calificado o no calificado coincide con una declaración local, gana lo local (avisando `:canon/shadowed` cuando tapa un nombre canónico).
- **Respeto al Principio 1:** que un archivo escriba `(title tarea "...")` bajo `{:vocab vocab.dcterms}` es una comodidad léxica local; al evaluarse, en el Anillo 0 entra siempre la identidad canónica `vocab.dcterms/title`, nunca fusionada por coincidencia de nombre con `vocab.schema/title`.

---

## 5. Descomposición por tareas y aterrizaje de SLDB

Este diseño se ejecuta en cuatro tareas enlazadas con las tareas ya existentes en `desk/tasks/`:

| # | Tarea | Depende de | Qué entrega |
|---|---|---|---|
| **1** | **Manifiesto `pkg.edn`, resolver topológico por anillo y `pkg check`** | `task-compilador-de-vocabularios-...` | Esquema `pkg.edn`, monotonía `ring <= N`, carga `1 → 2 → 3 → 4`, orígenes (`bundled`, `kimun/packages/*`, `kimun.lock.edn`), los 18 `vocab.*` formalizados como paquetes Anillo 1, `kimun pkg check` y chequeo en `check_rings.clj`. |
| **2** | **Resolución automática de namespaces por ámbito y unificación del Anillo 1** | Tarea 1 + `task-nombres-canonicos-con-skos-y-namespace-por-store` | Puerta única Clojure `(R A B)` → Anillo 0 (eliminando duplicación entre `lib.declare` y `lib.session`), resolvedor léxico en 4 pasos (`:vocab`, único en scope, ambigüedad local), deduplicación de `:iri` y `@prefix` determinista en `lib.rdf`. |
| **3** | **Templates por anillo, contrato uniforme de proyecciones y `kimun pkg new`** | Tarea 1 + `task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl` | Descriptores ejecutables y baterías mínimas de test para Anillos 1–4; salida uniforme `{:data :projection :lost :looked :empty-reason}` en `lib.views`, `lib.analysis`, `lib.notation` y `lib.models`; prueba de reconstrucción Anillo 2; `ops.envelope` + `:quarantine?` Anillo 4; generador `kimun pkg new`. |
| **4** | **Empaquetar SLDB sobre núcleo Kimun por anillos (`onto`, `docs`, `cli`, `migrate`)** | Tarea 2 + Tarea 3 + `task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl` | Primer paquete multi-anillo real externo al núcleo: `sldb/onto` (Anillo 1 sobre `dcterms`/`prov`/`skos`), `sldb/docs` (Anillo 3 con proyecciones y `:lost` sobre el corpus sintético de evaluación), `sldb/cli` + `sldb/migrate` (Anillo 4, `:quarantine? true` para formatos heredados `sldb_kgdb_semantic_export` / `KnowledgeNode`). |

Con la Tarea 4 en verde (`kimun pkg check` + contratos de anillo + corpus sintético de SLDB), `SLDB_1` deja de requerir su propio núcleo de grafo y pasa a operar como un conjunto limpio de paquetes sobre Kimun.
