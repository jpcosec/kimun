# Plan de tareas: Polylith bricks, `specir.core`, `def-bridge` y REPL como sala de control

Actualizado el `2026-12-19` tras el concilio (`w6Y:pS` y `w6Y:pT`) y con las decisiones **`D1`–`D9` fijadas**. Derivado de:
- [`docs/v2/principios.md`](../../../../docs/v2/principios.md) (Principio 9: núcleo mínimo y torre de abstracciones componibles)
- [`docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md`](../../../../docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md) (auditoría, anillos `0–4` vs. niveles de conocimiento `0–3`, reglas `L1`–`L8`, `specir.core`, decisiones `D1`–`D9`, `def-bridge` y REPL)
- [`desk/drawer/plans/taxonomia-de-ontologias/README.md`](../taxonomia-de-ontologias/README.md)

> **Cierre (`2026-12-19`):** Todas las tareas ejecutables quedaron implementadas y verificadas en `main` local (20 commits sobre `origin/main` `057a5e6f`, más este cierre). Suite completa: **`{:test 1082, :pass 10004, :fail 0, :error 0, :namespaces 203}`** (`runs/subagents/2026-12-19-closeout/`). `bb lint`, `bb arch`, `poly check` (6 proyectos), `bb oracle` (14/14), `bin/kimun include check`, `bb test-python` (4/4), `bb kondo` y `bb budget` (`over_budget: {}`) en verde. Fix final de cierre: `fe366b6e`.

> **Estado en `deskops`:** el plan vive aquí en el drawer hasta sanear `deskops doctor` en `/home/jp/anaconda3/bin/deskops` (hoy reporta errores preexistentes `store/model-unresolved` sobre `Task*Doc`).

---

## 1. Desglose en tareas (DAG refinado, 1 tarea = 1 commit)

### Etapa 0 — Candados estáticos (separando gates rápidos `<5 s` de gates con pod/análisis pesado)

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T1a`** *(hecha, `d891d3c1`)* — `L1` (`interface.*`), `component-prefixes` completos y `architecture.clj` | Regla **L1** de encapsulamiento `interface.*` y los 17 libs en `component-prefixes` en [`scripts/check_rings.clj`](../../../../scripts/check_rings.clj); arreglo real de `RingZeroNamespace` y `ring-of` en [`kimun/architecture.clj`](../../../../kimun/architecture.clj). | Ninguna | • Test negativo `L1`: require que salta `interface.*` falla `bb lint` (exit 1).<br>• Test `kimun.architecture-self-index-test`: 0 namespaces en `"module.other"`, `lib.declare`/`lib.models`/`lib.rdf` clasificados y 0 cruces prohibidos.<br>• `bb lint` y `bb test` dirigidos verdes. |
| **`T1b`** *(hecha, `91618453`)* — Gate separado `bb arch` (`L7`) | Exponer la validación de `kimun/architecture.clj` como tarea `bb arch` independiente (no dentro de `bb lint` `<5 s`, porque usa `pod-kimun-treesitter`). | `T1a` | • `bb arch` falla ante un namespace sin anillo o un cruce entre anillos y pasa verde en el repo. |
| **`T1c`** *(hecha, `fdbe6ab2`)* — Gate separado `clj-kondo` (`L8`) | Crear `.clj-kondo/config.edn` con 18 `:lint-as` para macros de `specir.core` y `declare`, `scripts/check_kondo.clj`, tarea `bb kondo` y fila en `08-distribucion.md §3`. | `T1a` | • `bb kondo` valida la configuración (y ejecuta `clj-kondo` si está instalado); `bb test-python` 4/4 OK. |

### Etapa 1 — Protocolos limpios y partición atómica de `ops`

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T3`** *(T3a hecha, `d40ef1b6`; extracción de impls concretas diferida)* — Auditoría de clausura + `ports` solo protocolos + `projects/core` | Auditoría mecánica de la clausura real del núcleo (`D3`: `base`, `ports`, `graph`, `trees`, `anchoring`); agregar `ParserPort`, `WorkspaceIO`, `LanguageReader`, `CapabilityProvider` + suites de conformidad en `pkg.contracts`. Crear `projects/core/deps.edn`. La extracción de `treesitter`/`datalevin`/`git` desde `ports` queda diferida para preservar el contrato público `RS2` de `versions.clj`/`release.clj`. | `T1a` (`D3` fijada) | • `poly check` sobre `projects/core` pasa sin `declare`, `pkg`, `query`, `rdf`, `ops`, `pdf` ni `scxml`.<br>• Suites de conformidad pasan sobre cada implementación concreta. |
| **`T4a`** *(hecha, `e411e891`)* — Extraer `workspace-io` de `ops` | Mover `activity` + `author` + `edit` + `files` + `grep` a `components/workspace-io/` detrás de `WorkspaceIO` + exponer `projection.interface.merge/merge3`. | `T3` (`D4` fijada) | • `check-workspace-io-contract` + 46 tests / 411 pass / 0 fail. |
| **`T4b`** *(hecha, `43953aeb`)* — Extraer `detector` de `ops` | Mover `kimun.ops.detector` a `components/detector/` con `interface.cljc` plano (`D2`). | `T4a` | • 67 tests / 459 pass / 0 fail. |
| **`T4c`** *(hecha, `27b28e1d`)* — Extraer `doctor` de `ops` | Mover `kimun.ops.doctor` a `components/doctor/` con `interface.cljc` plano (`D2`). | `T4b` | • 16 tests / 77 pass / 0 fail. |
| **`T4d`** *(hecha, `c3d3b17a`)* — Extraer `runtime` de `ops` | Mover `plugins` + `workspace` + `pod` + `stores` + `models` a `components/runtime/`, actualizar `sync-owner` a `kimun.runtime.plugins` y DAG estricto `ops-deps` + `ops-cycles`. | `T4c` | • 15 namespaces / 113 tests / 1156 pass / 0 fail + `bb test-python` 4/4. |
| **`T4e`** *(hecha, `bed46135`)* — Adelgazar `ops` + activar `L5`/`L6` | `ops` baja de 9.132 a 4.646 LOC; **L5** (techo 2500 LOC con baselines decrecientes) y **L6** (allowlist de `requiring-resolve`). | `T4d` | • `bb lint` + `bb arch` + `lint_test` (13 tests / 140 pass / 0 fail). |

### Etapa 2 — Manifiesto `brick.edn` (sobre estructura ya partida)

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T2`** *(hecha, `12aa10ec`)* — `brick.edn` + test dorado + `L2`/`L3`/`L4` + `D2` | Lector compartido `pkg/brick.cljc` (`D1`), 42 `brick.edn` (`components/*`, `bases/*`, `pods/treesitter`, `adapters/*`), eliminación de las 4 interfaces mixtas (`code`, `links`, `notation`, `typing`, `D2`) y reglas **L2**/**L3**/**L4**. | `T4e` (`D1`, `D2` fijadas) | • `brick_manifest_test` + 4 `interface_test` + `lint_test` (22 tests / 258 pass / 0 fail). |

### Etapa 3 — `specir.core`, proyecciones `:lost []` y `def-bridge`

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T5`** *(hecha, `30109187`)* — `specir.core` (Anillo 1) + mini-schema EDN (`D8`) | Mini-validador EDN en `base/schema.cljc` (`D8`, incluye `schema->json-schema` y `:map` desnudo) + `components/specir-core/` (10 clases de entidad, 13 relaciones sobre `graph.db`, `check-spec`, dentro de `projects/core`). | `T3` (`D8`, `D9` fijadas) | • `bb test` (22 tests / 178 pass / 0 fail), `poly check` verde en `projects/core`. |
| **`T6`** *(hecha, `c4745da3`)* — Proyecciones `specir.core → RDF/SHACL` (`:lost []`) + `def-bridge` | `rdf/specir_project.cljc` (cobertura 100% de `specir.core/primitives`, `:lost []` + `pySHACL` vivo) y `pkg/bridge.cljc` (`mini-BPMN → SQL` end-to-end). | `T5` | • `bb test` (9 tests / 42 pass / 0 fail; `pySHACL` vivo sin skip). |

### Etapa 4 — Catálogo único, REPL `what-if`, perfiles Polylith y descarga imperativa

| Tarea | Qué entrega (1 commit) | Depende de | Cómo se prueba |
|---|---|---|---|
| **`T7`** *(hecha, `f00f5208`)* — Colapsar los 3 catálogos en 1 (`CapabilityProvider`) | `pkg/capabilities.cljc` + brick fino `components/capabilities/` (mantiene `ops` bajo **L5**), montaje dinámico `:providers` en `bases/mcp` con JSON Schemas derivados y guardas `D5`, y `catalog-with-entries` en `code-mode`. | `T4e`, `T5` (`D5` fijada) | • `bb test` (4 namespaces / 17 tests / 666 pass / 0 fail). |
| **`T8`** *(hecha, `a545580e`)* — REPL `what-if` extendiendo `(proposals)` | `pkg/what_if.cljc` + `capabilities/interface.cljc` (`what-if` puro en memoria sobre `db` inmutable y `accept-what-if!` con rechazo `:what-if/rejected` y persistencia revertible vía `activity/record-write!`). | `T6`, `T7` | • `bb test kimun.capabilities` (3 tests / 30 pass / 0 fail; `git status` intacto y `revert!` limpio). |
| **`T9`** *(hecha, `1cde29e6`)* — Proyectos Polylith por perfil (`projects/{core,cli,http,mcp,kimun}`) | `projects/{cli,http,mcp}/deps.edn` con cono transitivo mínimo (Principio 9) + `docs/v2/19-polylith.md` actualizado (36 componentes, 3 bases, 5 perfiles + `development`). | `T4e`, `T7` | • `poly check` verde en los 6 proyectos + smoke standalone de `projects/core` (`:core-smoke-ok true :props 2`) + `bb test-python` 4/4. |
| **`T10a`** *(hecha, `19641a67`)* — `rewrite-clj` + `git merge-file`/`rg` | Fast path `rg --json` (con fallback Clojure), `git merge-file` detrás de `WorkspaceIO/io-merge3` y edición lossless `clj_edit.cljc` con `rewrite-clj`. | `T4a` | • Oráculos diferenciales (30 tests / 199 pass / 0 fail) + `bb budget` (`over_budget: {}`). |
| **`T10b`** *(diferida por `D6`)* — Pod separado `pod-kimun-io` en Rust (`D6`) | No necesario tras `T10a`: `bb budget` pasó holgadamente (`cold_local 7.39s/40s`, `query_warm 0.17s/8s`, `edit_read 0.75s/12s`, `resident_warm 0.18s/6s`). | `T10a` (`D6` fijada) | • Re-evaluar solo si `bb budget` excede límites en el futuro. |
| **`T11`** *(hecha, `6ffba442`)* — Acotar `query/datalog.cljc` frente a `datalevin` | `supported-in-memory-subset` congelado en `query/datalog.cljc` (`D7`), `make-datalevin-engine` (`DerivedEngine`) y prueba de equivalencia diferencial + wipe/rebuild contra `datalevin 1.2.11`. | `T3` (`D7` fijada) | • `bb test` (4 namespaces / 25 tests / 154 pass / 0 fail). |

---

## 2. Pirámide de pruebas transversales

1. **Gate rápido (`<5 s`):** `bb lint` (`L1`, `L2`–`L4` cuando entre `T2`, `versions check`) + `bin/kimun include check`.
2. **Gates separados (con pod / análisis estático / JVM):** `bb arch` (`T1b`), `clj-kondo` (`T1c`), `poly check` sobre todos los `projects/*`.
3. **Suites de conformidad por protocolo:** cada brick con `:implements P` corre la misma batería; si es `:optional? true`, la corre con backend presente **y** ausente.
4. **Oráculos y pruebas formales:** `bb oracle`, `bb lean` (Anillo 0 + equivalencia incremental) y pruebas diferenciales (Clojure vs. Rust pod; in-memory vs. Datalevin).
5. **Regresión sobre consumidores reales y REPL end-to-end:** `specIR` (`doctor`, `operational-value`, `anchors --since`, `:lost []`), `legos` (`make check` + SHACL `L1…L19`), `deskops` (`bb budget`), y ciclo `consulta nivel 3 → what-if → rechazo SHACL → corrección → accept! → revert!`.
