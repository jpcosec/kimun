# Plan de tareas: Polylith bricks, `specir.core`, `def-bridge` y REPL como sala de control

Actualizado el `2026-12-19` tras el concilio (`w6Y:pS` y `w6Y:pT`) y con las decisiones **`D1`–`D9` fijadas**. Derivado de:
- [`docs/v2/principios.md`](../../../../docs/v2/principios.md) (Principio 9: núcleo mínimo y torre de abstracciones componibles)
- [`docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md`](../../../../docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md) (auditoría, anillos `0–4` vs. niveles de conocimiento `0–3`, reglas `L1`–`L8`, `specir.core`, decisiones `D1`–`D9`, `def-bridge` y REPL)
- [`desk/drawer/plans/taxonomia-de-ontologias/README.md`](../taxonomia-de-ontologias/README.md)

> **Estado en `deskops`:** el plan vive aquí en el drawer hasta sanear `deskops doctor` en `/home/jp/anaconda3/bin/deskops` (hoy reporta errores preexistentes `store/model-unresolved` sobre `Task*Doc`). **`T1a` se implementa y verifica en esta sesión (sin commit).**

---

## 1. Desglose en tareas (DAG refinado, 1 tarea = 1 commit)

### Etapa 0 — Candados estáticos (separando gates rápidos `<5 s` de gates con pod/análisis pesado)

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T1a`** *(hecha, `d891d3c1`)* — `L1` (`interface.*`), `component-prefixes` completos y `architecture.clj` | Regla **L1** de encapsulamiento `interface.*` y los 17 libs en `component-prefixes` en [`scripts/check_rings.clj`](../../../../scripts/check_rings.clj); arreglo real de `RingZeroNamespace` y `ring-of` en [`kimun/architecture.clj`](../../../../kimun/architecture.clj). | Ninguna | • Test negativo `L1`: require que salta `interface.*` falla `bb lint` (exit 1).<br>• Test `kimun.architecture-self-index-test`: 0 namespaces en `"module.other"`, `lib.declare`/`lib.models`/`lib.rdf` clasificados y 0 cruces prohibidos.<br>• `bb lint` y `bb test` dirigidos verdes. |
| **`T1b`** *(hecha)* — Gate separado `bb arch` (`L7`) | Exponer la validación de `kimun/architecture.clj` como tarea `bb arch` independiente (no dentro de `bb lint` `<5 s`, porque usa `pod-kimun-treesitter`). | `T1a` | • `bb arch` falla ante un namespace sin anillo o un cruce entre anillos y pasa verde en el repo. |
| **`T1c`** — Gate separado `clj-kondo` (`L8`) | Crear `.clj-kondo/config.edn` con `:lint-as` para el DSL `specir.core` y baseline inicial en gate separado (no `<5 s`). | `T1a` | • `clj-kondo` corre sobre `components/` y `bases/` sin errores nuevos sobre el baseline. |

### Etapa 1 — Protocolos limpios y partición atómica de `ops`

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T3`** *(T3a hecha: protocolos + suites + `projects/core`; extracción de impls concretas pendiente)* — Auditoría de clausura + `ports` solo protocolos + `projects/core` | Auditoría mecánica de la clausura real del núcleo (`D3`: `base`, `ports` solo protocolos, `graph`, `trees`, `anchoring`); agregar `ParserPort`, `WorkspaceIO`, `LanguageReader`, `CapabilityProvider` + suites de conformidad en `pkg.contracts`; mover `treesitter`, `datalevin` y `git` a bricks adaptadores. Crear `projects/core/deps.edn`. | `T1a` (`D3` fijada) | • `poly check` sobre `projects/core` pasa sin `declare`, `pkg`, `query`, `rdf`, `ops`, `pdf` ni `scxml`.<br>• Suites de conformidad pasan sobre cada implementación concreta. |
| **`T4a`** — Extraer `workspace-io` de `ops` | Mover `activity` + `edit` + `grep` + `files` detrás de `WorkspaceIO` (delegando inicialmente a `rg` + `git merge-file`, `D4`). | `T3` (`D4` fijada) | • Suite `assert-workspace-io-contract!`: atomicidad, `:expected-hash`, merge 3-way, `refs/kimun/activities` + `revert!` LIFO, confinamiento de rutas. |
| **`T4b`** — Extraer `detector` de `ops` | Mover `kimun.ops.detector` a brick `detector`. | `T4a` | • Tests de `detector` + `bb budget` verdes. |
| **`T4c`** — Extraer `doctor` de `ops` | Mover `kimun.ops.doctor` a brick `doctor`. | `T4b` | • Tests de `doctor` + `bb test` dirigidos verdes. |
| **`T4d`** — Extraer `runtime` de `ops` | Mover `plugins` + `workspace` + `pod` a brick `runtime`. | `T4c` | • Tests incrementales/workspace/pod + `poly check` verdes. |
| **`T4e`** — Adelgazar `sdk` + activar `L5`/`L6` | Dejar `sdk` como composición fina sobre los bricks extraídos; activar `L5` (contador de LOC definido sobre `src/`, baseline por brick) y `L6` (allowlist de `requiring-resolve` para pods perezosos). | `T4d` | • `bb lint` + `bb test` + `bb budget` + `poly check` verdes sin romper `cli`, `http` ni `mcp`. |

### Etapa 2 — Manifiesto `brick.edn` (sobre estructura ya partida)

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T2`** — `brick.edn` + test dorado + `L2`/`L3`/`L4` | Crear `brick.edn` para código/pods/adaptadores (dejando `pkg.edn` solo para ontologías/datos, `D1`) con lector común; test dorado que reproduce las tablas previas de `check_rings.clj`; eliminar tablas duplicadas (**L2**), sumar chequeo de términos referenciados en ontologías (**L3**), aislamiento de opcionales (**L4**) y unificar estilo de interfaces (`D2`, eliminando los 4 bricks mixtos). | `T4e` (`D1`, `D2` fijadas) | • Test dorado: tablas derivadas == tablas previas.<br>• Tests negativos de monotonicidad de anillo, **L3** (término no en `:provides`) y **L4** (core → opcional).<br>• Tests de degradación con `KIMUN_POD=/noexiste` y `KIMUN_EMBEDDINGS=0`. |

### Etapa 3 — `specir.core`, proyecciones `:lost []` y `def-bridge`

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T5`** *(paralelizable con `T4`)* — `specir.core` (Anillo 1) + mini-schema EDN (`D8`) | DSL cerrado (~10 primitivas en este repo, `D9`: `class`/`extends`, `interface`, `brick`/`piece`, `port` `in`/`out`, `datatype`/`field`, `effect`, `constraint`, `anchor`/`doc`) sobre `graph`, sin importar `declare`/`pkg`/ontologías. Mini-validador EDN en `base` (`D8`, porque `malli` no viene en `bb`). Chequeo estático `out → in` y `:implements`. | `T3` (`D8`, `D9` fijadas) | • Aislamiento: `specir.core` evalúa dentro de `projects/core` sin `declare`, `pkg`, RDF/SHACL/OWL ni Python.<br>• Fixture en `test/`: declarar 1 brick de `kimun` y portar 1 lego (`fs-edit`) emite las mismas proposiciones esperadas.<br>• Test negativo de tipos + generadores `clojure.test.check`. |
| **`T6`** — Proyecciones `specir.core → RDF/SHACL` (`:lost []`) + `def-bridge` | Proyección obligatoria de cada primitiva de `specir.core` hacia RDF/SHACL con `:lost []` (test que bloquea primitivas sin proyección) + `def-bridge` especializando `def-projection` (`pkg/contracts.cljc`) con `:from`, `:to`, `:lost` calculado sobre el subgrafo origen y validación SHACL destino. | `T5` | • **Proyectabilidad:** toda primitiva de `specir.core` proyecta a RDF/SHACL con `:lost []` y conforma con `pyshacl`.<br>• **End-to-end de puente** (fixture `mini-BPMN → SQL` o `specir.core → Acme`): completo (`:lost []` + `conforms: true`), sin 1 regla (`:lost` exacto), término inválido (falla **L3**), mapeo inválido (`sh:Violation`). |

### Etapa 4 — Catálogo único, REPL `what-if`, perfiles Polylith y descarga imperativa

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T7`** — Colapsar los 3 catálogos en 1 (`CapabilityProvider`) | Unificar `mcp.cljc` (que **ya expone** `kimun_code_catalog`, `kimun_code_eval`, `kimun_eval`, `kimun_eval_write` `:read-only false`, `kimun_sexpr_catalog`), `code_mode.cljc` y `sdk/catalog.cljc` derivando todo desde `CapabilityProvider` + mini-schema EDN (`D8`). Gobierno `read-only` por defecto (`D5`). | `T4e`, `T5` (`D5` fijada) | • Test dorado: `tools/list == unión` esperada.<br>• Brick de prueba con `CapabilityProvider` aparece en `mcp`, `(sdk/catalog)` y `pkg doc` sin editar `mcp.cljc`.<br>• Mutación en modo read-only rechazada; escritura deja actividad revertible en `refs/kimun/activities`. |
| **`T8`** — REPL `what-if` extendiendo `(proposals)` | Extender `(proposals)`, `accept-proposal`, `dismiss-proposal` y `preview` existentes sobre `db` inmutable efímero (sin store ni atoms nuevos): aplicar declaraciones o `def-bridge` `:proposed`, correr SHACL + `:lost` + diff sin tocar disco, persistir solo con `accept!` vía `activity/record-write!`. | `T6`, `T7` | • No-mutación: `what-if` deja disco y `git status` intactos y devuelve `{:conforms :violations :lost :diff}`.<br>• Ciclo completo: propuesta inválida rechazada, válida aceptada → determinista sin LLM → `revert!` limpio. |
| **`T9`** — Proyectos Polylith por perfil (`projects/{core,cli,http,mcp,full}`) | Reemplazar el ensamblado único por perfiles que cargan solo núcleo + cono mínimo (Principio 9). Actualizar [`docs/v2/19-polylith.md`](../../../../docs/v2/19-polylith.md). | `T4e`, `T7` | • `poly check` verde sobre todos los `projects/*`.<br>• Smoke test y `bb budget` de arranque por perfil (`core` y `mcp` sin `pdf`, `notation` ni ontologías ajenas). |
| **`T10a`** — `rewrite-clj` + `git merge-file`/`rg` | Edición lossless de `.clj` con `rewrite-clj` (embebido en `bb`) y delegación `rg`/`git merge-file` detrás de `WorkspaceIO`. | `T4a` | • Oráculo diferencial contra implementación Clojure previa (`0` diffs) + `bb budget`. |
| **`T10b`** *(condicional)* — Pod separado `pod-kimun-io` en Rust (`D6`) | Solo si `bb budget` tras `T10a` prueba que `rg` + `git merge-file` no alcanza: segundo pod Rust separado (`ripgrep` crates + byte-spans), sin tocar el release estable de `pod-kimun-treesitter`. | `T10a` (`D6` fijada) | • `assert-workspace-io-contract!` diferencial (Clojure vs. Rust) + `bb budget` bajo `memcap 3`. |
| **`T11`** — Acotar `query/datalog.cljc` (1.817 LOC) frente a `datalevin` | Congelar subconjunto mínimo in-memory (queries exactas usadas por `support`/`action`, listadas en el commit) y delegar lo pesado a `datalevin` (`1.2.11`, `D7`). | `T3` (`D7` fijada) | • Equivalencia diferencial in-memory vs. `datalevin` sobre las queries de `support`/`action` + `DerivedEngine/verify` tras borrar LMDB. |

---

## 2. Pirámide de pruebas transversales

1. **Gate rápido (`<5 s`):** `bb lint` (`L1`, `L2`–`L4` cuando entre `T2`, `versions check`) + `bin/kimun include check`.
2. **Gates separados (con pod / análisis estático / JVM):** `bb arch` (`T1b`), `clj-kondo` (`T1c`), `poly check` sobre todos los `projects/*`.
3. **Suites de conformidad por protocolo:** cada brick con `:implements P` corre la misma batería; si es `:optional? true`, la corre con backend presente **y** ausente.
4. **Oráculos y pruebas formales:** `bb oracle`, `bb lean` (Anillo 0 + equivalencia incremental) y pruebas diferenciales (Clojure vs. Rust pod; in-memory vs. Datalevin).
5. **Regresión sobre consumidores reales y REPL end-to-end:** `specIR` (`doctor`, `operational-value`, `anchors --since`, `:lost []`), `legos` (`make check` + SHACL `L1…L19`), `deskops` (`bb budget`), y ciclo `consulta nivel 3 → what-if → rechazo SHACL → corrección → accept! → revert!`.
