# 19 — Modelo Polylith del repo

> Cómo se organiza el código desde la conversión Polylith y el endurecimiento de
> «Polylith semántico por anillos» (`2026-12-19`, Principio 9 en
> `docs/v2/principios.md` y diseño en
> `docs/v2/drafts/diseno-polylith-bricks-y-paquetes.md`). La autoridad de capas
> sigue siendo `03 §1` y `scripts/check_rings.clj`; este documento describe la
> forma física que esas capas adoptan.

## Qué hay

- **Componentes** (`components/<nombre>/`, `src/kimun/<nombre>/…`): **36** bricks
  agrupados por anillo (`kernel` < `lib` < `ops` < `face`):
  - **Kernel / Core (`ring 0–1`):** `action`, `anchoring`, `base`, `graph`,
    `ports`, `projection`, `query`, `specir-core` (anillo 1 cerrado sobre `graph`),
    `support`, `trees`.
  - **Lib (`ring 1–2`):** `analysis`, `clojure`, `code`, `declare`, `languages`,
    `links`, `markdown`, `models`, `notation`, `pdf`, `pkg`, `rdf`, `scxml`,
    `session`, `typing`, `views`, `yaml`.
  - **Ops (`ring 3`, DAG estricto `ops-deps`):** `workspace-io` (hoja pura bajo
    `WorkspaceIO`), `capabilities` (catálogo `CapabilityProvider` y `what-if`),
    `ops` (SDK fino y composición), `runtime` (`plugins`, `workspace`, `pod`,
    `stores`, `models`), `detector` y `doctor`.
  - **Face compartidos (`ring 4`):** `errors`, `out`, `code-mode`.
- **Bases** (`bases/<nombre>/`, sin namespaces de interfaz): los ejecutables
  `cli` (`kimun.cli.*`), `http` (`kimun.http.*`, incluido `serve`) y `mcp`
  (`kimun.mcp.*`, incluido el comando stdio y el montaje dinámico de `:providers`).
- **Manifiestos (`D1`):** cada componente (`components/*/brick.edn`), base
  (`bases/*/brick.edn`), pod (`pods/treesitter/brick.edn`) y adaptador
  (`adapters/{semantic,pdf,embeddings}/brick.edn`) declara su `brick.edn`
  validado con `components/pkg/src/kimun/pkg/brick.cljc` (`pkg.edn` queda para
  ontologías y paquetes de datos).
- **Proyectos (`projects/`):** 5 perfiles por cono de dependencias (Principio 9):
  - `projects/core/deps.edn` — clausura mínima (`anchoring`, `base`, `graph`, `ports`, `specir-core`, `trees`).
  - `projects/mcp/deps.edn` — `bases/mcp` + su cono transitivo (sin `cli`, `http`, `code-mode`, `detector`, `doctor`, `errors`).
  - `projects/http/deps.edn` — `bases/http` + su cono transitivo (sin `cli`, `mcp`, `capabilities`, `code-mode`, `doctor`).
  - `projects/cli/deps.edn` — `bases/cli` + su cono transitivo (sin `http`, `mcp`, `capabilities`).
  - `projects/kimun/deps.edn` — bundle completo publicable (3 bases y 36 componentes).
  - El proyecto `development` (raíz: `:dev`/`:test` en `deps.edn` y `:paths` de `bb.edn`) corre el desarrollo y la suite completa.
- `src/` ya no contiene ningún namespace de kimun.

## La regla de la interfaz (`D2`)

- Un componente de un solo módulo expone un único `kimun.<nombre>.interface` plano
  (`specir-core`, `detector`, `doctor`, `capabilities`, `clojure`, `scxml`); un
  componente multimódulo expone `kimun.<nombre>.interface.<sub>`. Ningún
  componente puede mezclar `interface.cljc` con `interface/` (`check-mixed-interfaces`
  en `scripts/check_rings.clj`).
- Fuera del componente nadie requiere su implementación interna (**L1** en
  `bb lint` y error 101 en `poly check`).
- Las interfaces son wrappers delegantes; los vars dinámicos se exponen mediante
  funciones `with-*`.
- Las bases no tienen interfaz ni se requieren entre sí (`cli` alcanza `http` y
  `mcp` mediante `lazy-call` con símbolo citado, dentro de la allowlist **L6**).

## Candados estáticos (`L1`–`L8`)

- **Gate rápido (`bb lint`):**
  - **L1:** encapsulamiento estricto por `interface` / `interface.*`.
  - **L2:** completitud y monotonicidad de anillos en `brick.edn` (+ `D2` sin interfaces mixtas).
  - **L3:** verificación de términos `:uses-terms` contra `:provides` en `pkg.edn`.
  - **L4:** aislamiento de opcionales (ningún brick core anillo 0 requiere un brick `:optional? true`).
  - **L5:** ratchet de LOC no vacías en `src/` por brick (techo 2500 con baselines decrecientes).
  - **L6:** allowlist de `(requiring-resolve ...)` (`kimun.cli.main`, `kimun.mcp.mcp`).
  - Además: DAG de `lib-deps` y `ops-deps`, `sync-owner` (`kimun.runtime.plugins`), docstrings y `versions check`.
- **Gates separados:**
  - **L7 (`bb arch`):** auto-indexación con `kimun/architecture.clj` (0 `module.other`, 0 ciclos, 0 cruces).
  - **L8 (`bb kondo`):** `.clj-kondo/config.edn` con `:lint-as` para macros de `specir.core` y `declare`.

## Herramientas

- **`poly` (`poly check`, `poly info`)** verifica la estructura JVM en los 5 perfiles + `development`.
- **Babashka es la puerta operativa**: `bb lint`, `bb arch`, `bb kondo`, `bb test`, `bb oracle`, `bb budget`, `bb test-python`, `bb lean`, `bin/kimun include check`, `bb jar`.
