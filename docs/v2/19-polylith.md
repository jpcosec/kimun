---
estado: vigente
posee: modelo físico del código: componentes, bases, conos y proyectos
fuentes: [components/*/brick.edn, bases/*/brick.edn, projects/*/deps.edn, workspace.edn, scripts/check_rings.clj]
al: 2026-12-24
---

# 19 — Modelo Polylith del repo

> Cómo se organiza el código y cómo se agrega una pieza. Las cifras y las listas de componentes no
> se repiten aquí: las poseen los `brick.edn` (principios en `docs/README.md`). La autoridad de
> capas sigue siendo `03 §1` y `scripts/check_rings.clj`; este documento describe la forma física
> que esas capas adoptan. Contexto de diseño (borrador): `drafts/diseno-polylith-bricks-y-paquetes.md`.

## Qué hay

Para ver el inventario actual, consulta los manifiestos:

```sh
ls components bases projects                                         # qué hay
grep -ho ':layer :[a-z]*' components/*/brick.edn | sort | uniq -c    # cuántos por capa
```

- **Componentes** (`components/<nombre>/`, `src/kimun/<nombre>/…`): cada uno es un **brick**
  con capa `kernel` < `lib` < `ops` < `face`.
  - **kernel:** el núcleo (`base`, `ports`, `graph`, `trees`, `anchoring`, `specir-core`, …).
  - **lib:** lectores, lenguajes, modelos, ontologías y motores sobre el kernel.
  - **ops:** composición y entrada/salida (`workspace-io`, `ops`, `runtime`, `capabilities`,
    `detector`, `doctor`), con un DAG estricto entre ellos (`ops-deps`).
  - **face:** piezas compartidas por varias bases (`errors`, `out`, `code-mode`).
- **Bases** (`bases/<nombre>/`, sin namespaces de interfaz): los ejecutables `cli`
  (`kimun.cli.*`), `http` (`kimun.http.*`, incluido `serve`) y `mcp` (`kimun.mcp.*`, incluido el
  stdio y el montaje dinámico de `:providers`).
- **Manifiestos (`D1`):** cada componente, base, pod (`pods/treesitter/brick.edn`) y adaptador
  (`adapters/*/brick.edn`) declara su `brick.edn`, validado con
  `components/pkg/src/kimun/pkg/brick.cljc` (`pkg.edn` queda para ontologías y paquetes de datos).
  Campos: `:id`, `:kind`, `:layer`, `:ring`, `:optional?`, `:requires`, `:provides`, `:implements`,
  `:external-libs`, `:fallback`.
- **Proyectos** (`projects/<nombre>/deps.edn`): perfiles por cono (abajo) y el bundle publicable
  `projects/kimun`, que además tiene los tests de todo el repo (`projects/kimun/test`). Un project
  incluye sus bricks con `:local/root`; las librerías las declara el `deps.edn` de cada brick. El
  proyecto `development` (raíz: `:dev`/`:test` en `deps.edn`) es el REPL con todo el código:
  `development/src/dev/kimun.clj`.
- `src/` ya no contiene ningún namespace de kimun.

## Qué es un cono

Un **cono** es la clausura transitiva de dependencias de un brick externo (una base como `cli`,
`http` o `mcp`, o un producto como `deskops` o `specIR`). Un **proyecto** es el **núcleo mínimo más
el cono** de lo que ese producto usa, y nada más: es lo que asegura que un producto no cargue
bricks que no necesita (Principio 9). Cada brick externo tiene su propio cono.

- `projects/core`: la clausura mínima (el núcleo, sin `declare`, `pkg`, `rdf` ni `ops`).
- `projects/cli`, `projects/http`, `projects/mcp`: cada uno, el cono de su base.
- `projects/kimun`: el bundle completo.

Hoy los conos **se escriben a mano** en `projects/*/deps.edn`: los `:requires` de los `brick.edn`
de las bases están vacíos, así que la clausura calculada desde los manifiestos da 0 componentes.
Además, los conos de `cli`, `http` y `mcp` abarcan casi todo el repo, porque las libs se arrastran
entre sí (`declare`, `session`, `pkg`, `rdf`). La dirección acordada es que el cono se calcule
desde la declaración de cada brick y no se escriba (`bitacora.md`, 2026-12-21).

**El `:ring` de un `brick.edn` no son los anillos de dato** (0 núcleo canónico … 4 caras, de
`drafts/diseno-anillos-templates-y-paquetes.md`): aquí solo guarda la monotonía (un brick no
requiere otro de un `:ring` mayor, regla L2) y el aislamiento de opcionales (L4).

## La regla de la interfaz (`D2`)

- Un componente de un solo módulo expone un único `kimun.<nombre>.interface` plano; un componente
  multimódulo expone `kimun.<nombre>.interface.<sub>`. Ningún componente puede mezclar
  `interface.cljc` con `interface/` (`check-mixed-interfaces` en `scripts/check_rings.clj`).
- Fuera del componente nadie requiere su implementación interna (**L1** en `bb lint` y error 101
  en `poly check`).
- Las interfaces son wrappers delegantes; los vars dinámicos se exponen mediante funciones `with-*`.
- Las bases no tienen interfaz ni se requieren entre sí (`cli` alcanza `http` y `mcp` mediante
  `lazy-call` con símbolo citado, dentro de la allowlist **L6**).

## Cómo se agrega un brick

1. **Carpeta y namespaces:** `components/<nombre>/src/kimun/<nombre>/…` y
   `components/<nombre>/test/kimun/<nombre>/…` (guión del nombre → `_` en el directorio). Interfaz
   según `D2`. Un componente nuevo no requiere la implementación de otro, solo su `interface`.
2. **`components/<nombre>/brick.edn`** con los campos de arriba. Un brick de capacidad (lo que un
   producto elige o lo que un agente invoca) declara además qué implementa y qué ofrece; uno interno
   chico y puro basta con `:id`, `:layer`, `:ring`, `:requires`, `:provides`.
3. **Registrarlo en `scripts/check_rings.clj`** (**hoy a mano**: tablas del propio script): una lib
   en `libs`, `component-prefixes` y `lib-deps`; un módulo del kernel en `kernel-component-prefixes`;
   uno de `ops` en `ops-components` y `ops-deps`. Una arista nueva entre libs es una violación
   mientras no se agregue a `lib-deps`, y un ciclo la hace fallar.
4. **`components/<nombre>/deps.edn`** con las librerías que usa (`src` en `:deps`, las que solo usa
   el test en el alias `:test`); la versión se declara en `versions.edn`. Sin `deps.edn`, `poly` no
   ve el brick.
5. **Ponerlo en los classpaths** (**hoy a mano**): `deps.edn` (`:dev` y `:test`), `bb.edn`
   (`:paths` y el classpath de la tarea `jar`) y los `projects/*/deps.edn` cuyo cono lo incluya.
6. **Validar:** docstrings en todo var público, tests del componente, y luego `bb lint`, `bb arch`
   y `poly check` (receta de la máquina compartida en `docs/operacion-agentes.md`).

Los pasos 3 y 5 duplican lo que ya dice el `brick.edn`; son la deriva que la bitácora propone
eliminar generando esas tablas desde los manifiestos.

## Candados estáticos (`L1`–`L8`)

- **Gate rápido (`bb lint`):**
  - **L1:** encapsulamiento estricto por `interface` / `interface.*`.
  - **L2:** completitud y monotonicidad del `:ring` en `brick.edn` (más `D2`: sin interfaces mixtas).
  - **L3:** verificación de términos `:uses-terms` contra `:provides` en `pkg.edn`.
  - **L4:** aislamiento de opcionales (ningún brick core de `:ring 0` requiere un brick `:optional? true`).
  - **L5:** trinquete de LOC no vacías en `src/` por brick (`brick-loc-limit` y `brick-loc-baselines`).
  - **L6:** allowlist de `(requiring-resolve ...)` (`requiring-resolve-allowlist`).
  - Además: DAG de `lib-deps` y de `ops-deps`, `sync-owner`, docstrings y `versions check`.
- **Gates separados:**
  - **L7 (`bb arch`):** auto-indexación con `kimun/architecture.clj` (0 `module.other`, 0 ciclos, 0 cruces).
  - **L8 (`bb kondo`):** `.clj-kondo/config.edn` con `:lint-as` para macros de `specir.core` y `declare`.

## Herramientas

- **`clojure -M:poly check`** verifica interfaces, ciclos y projects; corre en CI. `clojure -M:poly info`
  muestra qué bricks hay y cuáles cambiaron.
- **`clojure -M:poly test`** corre solo los tests de lo que cambió desde el tag `stable-main` y de lo
  que depende de eso. CI mueve ese tag cuando `main` queda en verde: antes, `git fetch --tags --force`.
  Los tests corren desde el project `kimun`, en un proceso aparte (`workspace.edn`).
- **`scripts/test_jvm.sh [FILTRO…]`** corre la suite completa en la JVM, repartida en procesos.
- **`clojure -M:dev:test`** abre el REPL con todo el código.
- **Babashka es la puerta operativa**: `bb lint`, `bb arch`, `bb kondo`, `bb test`, `bb oracle`,
  `bb budget`, `bb test-python`, `bb lean`, `bin/kimun include check`, `bb jar`.
- `scripts/poly_move.clj` fue la herramienta de la migración de `src/` a `components/`; ya se usó y
  no forma parte del flujo de desarrollo.
