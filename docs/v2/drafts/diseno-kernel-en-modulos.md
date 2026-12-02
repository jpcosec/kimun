# El kernel en los ocho módulos del spec, y el store viejo fuera del kernel

> Borrador del coordinador (2026-11-29). El dueño pidió hacerlo: «dale con el kernel». El objetivo
> lo fija `docs/v2/principios.md` («El kernel en módulos»). La fuente es
> `~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modulos.md`. Lo que sigue es diseño del
> coordinador, no decisión del dueño.

## 1. Punto de partida (medido el 2026-11-29)

- **139 namespaces y 161 archivos de prueba.** Los anillos de `scripts/check_rings.clj` se
  cumplen, pero son cinco capas por tecnología (kernel puro, host, motor, superficie y plugins,
  CLI) y no los módulos del spec.
- **El store Merkle viejo.** Lo forman `kernel.{store, revision, mmap, route, route-tree, plan,
  node, edge, tree, anchor}`, `host.{fs-store, store-cache}`, `surface.store-io`,
  `surface.models.store` y `surface.markdown.plan`.
  - No es un rincón: es la persistencia de un sistema de documentos completo. Lo usan
    `surface.docs` y todo lo que cuelga de él: `fields`, `sections`, `semantic`, `diagnostics`,
    `changes`, `index.*`, las vistas HTTP y `graph.{edges, store, export}`. También los grupos
    de CLI `docs`, `fields`, `models`, `edges`, `predicates`, `semantic`, `sections`, `find`,
    `corpus`, `include build` y casi todo `stores`.
  - En ese store viven el registro de qué archivo es qué documento bajo qué modelo, los
    descriptores de modelo, las aristas `relate` y el DAG semántico.
  - Unas 665 de las 1194 pruebas lo tocan.
  - El camino nuevo (declaraciones, `kernel.db`, vistas, Sostén, MCP, bridge) no lo usa. Solo
    hay dos hilos: `plugins.graph-db`, que llama `graph.store/canonical`, y `plugins.sexpr-sdk`,
    que llama `store-io/store?`.
- **Cruces de módulo dentro de lo que va al kernel.** Hoy son seis:
  1. `host.datalevin` (un puerto) usa `datalog/kimun-schema` y `db->tx-data`.
  2. `kernel.db` (Grafo) usa `datalog/q`, `pull` y `db->datoms`: Grafo depende de Consulta.
  3. `plugins.views` (Consulta) usa `support/certainty` y `support/zone`: Consulta depende de
     Sostén.
  4. `plugins.graph-db` usa `graph.store` (store viejo) y `surface.declared-anchors` (Anclaje).
  5. `surface.declared-anchors` (Anclaje) usa `surface.models.capture/aligned-spans`, que está
     en una librería.
  6. `surface.markdown.ast` y `surface.parse-contract` usan `host.store-cache/parser-version`,
     que es del store viejo.

  Además, `plugins.authoring` mezcla escribir sobre la versión vista (Proyección) con comprobar
  declaraciones (`declare/read-project`). Comprobar es decidir si un cambio se permite, y el
  spec lo deja fuera de Proyección.

## 2. Decisión sobre el store viejo

El plan aprobado (`plan-producto.md`, «Transversal») dice: «Nada se borra hasta que su reemplazo
corre; entonces se borra entero». Hoy no corre un reemplazo para el registro de documentos, los
modelos declarados, `fields set` ni `relate`. Por eso esta vez el store **sale del kernel sin
borrarse**:

- Va a una librería en cuarentena, `kimun.legacy.*`.
- Nada fuera de las caras y de `kimun.ops` puede requerirla.
- La deuda que quede se escribe en `check_rings` como lista que solo puede achicarse.

Retirarlo por capacidad sigue en el drawer
(`task-retire-the-previous-store-once-declarations-replace-it`, §5), ahora con el mapa de qué
reemplaza a qué.

## 3. El mapa

El prefijo de cada namespace dice su módulo, para que `check_rings` lo haga cumplir.

### Kernel (`kimun.kernel.<módulo>.*`)

| Módulo | Namespaces de hoy → nuevos |
|---|---|
| **base** (errores y hallazgos compartidos; el lenguaje común) | `kernel.err`, `kernel.canon`, `kernel.ref` (el sobre `kernel.envelope` salió a `ops.envelope`; ver la nota de abajo) |
| **ports** (Puertos) | `kernel.ports` → `ports.core`; `host.{hash, lazy, text, ulid, default, git, seen, author, treesitter, datalevin}` |
| **graph** (Grafo) | `kernel.db`, `kernel.types` |
| **query** (Consulta) | `kernel.datalog` (el resto salió a `lib.views`; ver la nota de abajo) |
| **trees** (Árboles) | `trees.language`: solo el contrato genérico de un lenguaje (lo de Markdown y Clojure salió a `lib.markdown` y `lib.clojure`; ver la nota de abajo) |
| **anchoring** (Anclaje) | `surface.declared-anchors` → `anchoring.declared`; la tabla genérica de estados de marcas y avanzar → `anchoring.marks` (lo de Markdown salió a `lib.markdown.anchors`) |
| **projection** (Proyección) | `kernel.merge`; de `plugins.authoring`, la escritura sobre la versión vista (hash esperado, fusión en tres vías) → `projection.write` |
| **support** (Sostén) | `plugins.support` |
| **action** (Acción) | vacío por ahora. El dueño pidió el 2026-11-30 que exista, con hooks y un lugar para código ejecutable, según la definición de `abiertos/hooks.md` del spec de sldb: drawer `task-modulo-accion-del-kernel-kimun-kernel-action-hooks-y-un-lugar-para-co` |

**Reglas de dependencia.** Cada módulo puede requerir `base` y lo que dice el spec. Puertos no
requiere a nadie más; Grafo, solo Puertos. Consulta y Árboles requieren Grafo, y Árboles también
Puertos. Anclaje requiere Árboles, Grafo y Puertos. Proyección requiere Árboles, Grafo, Anclaje y
Puertos. Sostén requiere Grafo, Consulta y Anclaje. Ningún módulo del kernel requiere `lib`,
`legacy`, `ops` ni `face`. La regla de ring 0 sin `def` global mutable vale para todo el kernel
menos `ports`.

### Librerías (`kimun.lib.<nombre>.*`)

Pueden requerir el kernel y otras librerías, nunca `legacy`, `ops` ni `face`.

| Librería | Namespaces |
|---|---|
| `lib.declare` (declaraciones evaluadas y recetas) | `surface.{declare, reading, generate, propositions, include}`; de `plugins.authoring`, lo propio de declaraciones (comprobar, generar formas) |
| `lib.session` (evaluar en sesión) | `engine.session`, `kernel.repl` |
| `lib.models` (documentos con forma) | `surface.models.*` menos `store`; `surface.parse-contract` |
| `lib.links` | `surface.links.*` |
| `lib.analysis` (caminos, ciclos, centralidad) | `graph.{analysis, query, io}`; `ast-compact` |
| `lib.notation` | `plugins.notation`, `plugins.spec-export`, `surface.spec-read` |
| `lib.typing` | `plugins.typing` |
| `lib.views` (vistas y la forma de grafo que entrega una consulta) | `plugins.views` → `views.views`; `plugins.graph-db` → `views.graph`; `graph.model` → `views.model`; `graph.traversal` → `views.traversal` |
| `lib.markdown` (el lenguaje Markdown) | `{cst, cst-ast, ast, profile, inline, render, blocks}`; `anchors` (secciones, bloques, spans, candidatos por hash, y su mapa de lenguaje) |
| `lib.clojure` (el lenguaje Clojure) | `anchors` (elementos de nivel superior y su mapa de lenguaje) |
| `lib.languages` (registro) | `kimun.lib.languages/default`: Markdown y Clojure, en ese orden |

> Nota (2026-11-30): se sacó del kernel lo que usan pocos y cambia (criterio de
> `mecanismos/modulos.md` del spec de sldb): `kernel.base.envelope` → `ops.envelope` (el sobre es la forma del resultado que produce Operación y que las caras muestran; las caras pueden requerir `ops`, y `ops` no puede requerir `face`);
> `kernel.ports.author` → `ops.author`; `kernel.query.{views, graph, model, traversal}` →
> `lib.views.{views, graph, model, traversal}`. `node-id` pasó de `query.graph` a `kernel.base.ref`.

> Nota (2026-11-30, Árboles y Anclaje genéricos): Árboles vale para todo tipo de fuente, así que
> agregar un lenguaje ya no toca el kernel. `kernel.trees` queda solo con `language`, el contrato
> de un lenguaje como mapa de funciones (`:id :accepts? :locator :parts :find`; `:states` cuando
> el lenguaje propone candidatos propios; `:unsupported`, el motivo en sus palabras).
> `kernel.anchoring.declared` ancla, comprueba y re-ancla con los `:languages` que recibe, y la
> máquina de estados genérica sigue en el kernel (`anchoring.marks/mark-states` y `advance-marks`
> leen a través de dos funciones de búsqueda). Movimientos: `kernel.trees.{cst, cst-ast, profile,
> ast, inline, render, blocks}` → `lib.markdown.*`; `kernel.trees.clojure-anchors` →
> `lib.clojure.anchors`; `kernel.trees.ast-compact` → `lib.analysis.ast-compact`; lo de Markdown
> de `kernel.anchoring.marks` (secciones, bloques, spans, candidatos) → `lib.markdown.anchors`.
> Quien llama a `declared` pasa `kimun.lib.languages/default`. Las salidas de `declare anchors`,
> `certainty` y `consequences` no cambian.
> Consulta queda con un solo lenguaje, Datalog.

### Store viejo en cuarentena (`kimun.legacy.*`)

`kernel.{store, revision, mmap, route, route-tree, plan, node, edge, tree, anchor}`,
`host.{fs-store, store-cache}`, `surface.{store-io, docs, fields, sections, semantic,
diagnostics, changes, heartbeat, signals}`, `surface.models.store`, `surface.markdown.plan`,
`surface.index.*` y `graph.{edges, store, export}`. Pueden requerir el kernel y las librerías.
Mantienen su estructura interna; no se reordenan por dentro.

### Operaciones y caras

- `kimun.ops.*` es la capa que compone, porque Operación no es un módulo: `plugins.sexpr-sdk`
  → `ops.sdk`, `plugins.core-plugins` → `ops.plugins`. Puede requerir todo menos `face`.
- `kimun.face.*`:
  - `cli.*` → `face.cli.*`
  - `surface.mcp` → `face.mcp`
  - `surface.http.*` → `face.http.*`
  - `surface.errors` → `face.errors`
  - `surface.code-mode` → `face.code-mode`

  Pueden requerir todo.

## 4. Cómo se hace

Son dos tareas en serie en un worktree. Las dos quedaron integradas el 2026-11-30 (`0c4db4d8` y `183fc7e9`):

1. **`task-cortar-los-cruces-de-modulo-antes-de-mover`.** Se cortan los seis cruces y se parte
   `authoring` sin mover archivos, para que el renombre sea mecánico:
   - La traducción a Datalevin (`kimun-schema`, `db->tx-data`) pasa al lado de Grafo o
     Consulta, y el puerto recibe datos ya traducidos.
   - `datalog-q` y `pull` salen de `kernel.db` y van al namespace de Consulta.
   - La anotación de certeza de las vistas se hace en la operación (`sexpr-sdk`), no dentro de
     `view-data`. La respuesta de la vista es la misma.
   - `graph-db` deja de requerir `graph.store`: se copia `canonical` o se mueve a Consulta.
     `endpoint-ref` pasa a `kernel.ref`.
   - `aligned-spans` pasa a Árboles.
   - `parser-version` pasa a `host.treesitter`.
   - `sexpr-sdk` deja de usar `store-io/store?` y lee `seen.edn` sin exigir `store.edn`.
2. **`task-namespaces-por-modulo-y-regla-en-check-rings`.**
   - Mover y renombrar los namespaces según §3, con sus pruebas.
   - Reescribir `check_rings` con las reglas de §3 y la lista de deuda de `legacy`.
   - Poner al día las anclas de `kimun/*.clj`, que anclan al propio código: una ancla
     a un namespace renombrado queda suelta y se ve en Sostén.
   - Poner al día `AGENTS.md`, `docs/v2/03-estandares-de-codigo.md` y `docs/v2/principios.md`.

**Invariantes de ambas:** `bb lint`, `bb test` y `bb oracle` en verde, `bin/kimun include check`
limpio, las pruebas del bridge, vitest, el build y las e2e. Ni la CLI ni las herramientas MCP
cambian de nombre ni de comportamiento.

## 5. Retirar el store por capacidad (completado — `kimun.legacy.*` retirado el 2026-12-02)

| Lo que daba el store anterior | Qué lo reemplaza | Estado |
|---|---|---|
| Registro archivo → documento → modelo | `(isa (files "…") Clase)` y `(def-projection …)` declarados | **retirado y reemplazado** |
| Descriptores de modelo (`models/*`) | `(def-class …)`, `(def-shape …)` SHACL y `(def-projection …)` | **retirado y reemplazado** |
| `fields get/set` y `extract`/`render`/`validate` | `fields` / `direct` sobre proyecciones y `write-projection!` | **retirado y reemplazado** |
| `edges`, `predicates`, `semantic`, `find`, `graph` | Declaraciones en `kimun/*.clj` + SDK (`graph-data`, Datalog, SPARQL) | **retirado y reemplazado** |
| `stores sense/health/heartbeat/changed/seen` | Certeza y consecuencias de Sostén + git (`seen.edn` solamente) | **retirado y reemplazado** |
| Revisiones, historia, `stores init|check|verify`, `include build` | git + `kimun include check` | **retirado sin reemplazo propio** |
