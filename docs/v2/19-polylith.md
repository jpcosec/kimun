# 19 — Modelo Polylith del repo

> Cómo se organiza el código desde la conversión Polylith (fases 2026-12-14/15,
> `runs/subagents/2026-12-14-polylith-p*/REPORT.md`). La autoridad de capas sigue
> siendo `03 §1`; este documento describe la forma física que esas capas adoptan.

## Qué hay

- **Componentes** (`components/<nombre>/`, `src/kimun/<nombre>/…`): un brick por
  módulo de los antiguos anillos `kernel`, `lib` y `ops`, más las piezas de cara
  compartidas. Al 2026-12-15 hay 29: `action analysis anchoring base clojure code
  code-mode declare errors graph languages links markdown models notation ops
  out pkg ports projection query rdf scxml session support trees typing views
  yaml`.
- **Bases** (`bases/<nombre>/`, sin namespaces de interfaz): los ejecutables.
  `cli` (`kimun.cli.*`, antiguo `kimun.face.cli.*`), `http` (`kimun.http.*`,
  antiguo `kimun.face.http.*` más el comando `serve`, que es la entrada HTTP) y
  `mcp` (`kimun.mcp.*`: el manejador puro antiguo `kimun.face.mcp` →
  `kimun.mcp.mcp`, y el comando stdio `kimun.mcp.command`, antiguo
  `kimun.face.cli.commands.mcp` — ese comando **es** la entrada MCP: lee stdin y
  llama a `handle-line` con el `run` inyectado).
- **Proyectos** (`projects/`): `projects/kimun/deps.edn` ensambla las 3 bases y
  los 29 componentes (es el bundle publicable; el jar se construye con ese
  classpath). El proyecto `development` (raíz: `:dev`/`:test` en `deps.edn` y
  `:paths` de `bb.edn`) se conserva para desarrollar y correr la suite.
- `src/` ya no contiene ningún namespace de kimun.

## La regla de la interfaz

- Un componente solo expone sus namespaces `kimun.<nombre>.interface.<sub>`
  (con dos herencias del piloto en `scxml`/`clojure`/`typing`/`links`/
  `notation`, que usan un único `kimun.<nombre>.interface`). Fuera del
  componente nadie requiere su implementación: `poly check` lo hace cumplir
  (error 101 fuera de la interfaz) y `bb lint` cumple las capas.
- Las interfaces son wrappers delegantes: funciones como
  `(defn f [& args] (apply impl/f args))` (un `with-redefs` sobre la impl se ve
  a través de ellas), macros como macros delegantes y valores/protocolos como
  alias `def` (fotografía del valor: se reportan al generar). Los vars
  dinámicos no se aliasan: el dueño expone una función `with-*` que liga el
  var y llama a un thunk (ejemplo: `kimun.session.interface.session/with-shape-violations-fn`).
- Las bases no tienen interfaz: dentro de una base se requieren sus propios
  namespaces directamente (`kimun.cli.*` entre sí). Una base **no** puede
  depender de otra base ni un componente de una base. Por eso el comando
  `serve` vive en la base `http` y el comando `mcp` en la base `mcp`: la base
  `cli` los alcanza por `lazy-call` con símbolo citado
  (`kimun.http.serve/dispatch`, `kimun.mcp.command/dispatch`) e inyectando
  `run` (y la versión, en MCP) en el `ctx`, exactamente como antes de la
  conversión — el símbolo citado no es un require y `poly check`/lint no lo
  cuentan como dependencia entre bases; en runtime el proyecto `kimun` (o el
  de desarrollo) pone las tres bases en el classpath.
- Las piezas que más de una base usa son componentes, no código de una base:
  `errors` (contrato de salida de errores, usado por `cli` y por `http`),
  `out` (envoltorios y renderizado, usado por `cli`, `http` y `mcp`) y
  `code-mode` (superficie Code Mode/sci, usada por el comando `code` y su
  worker dentro de `cli`).

## Capas (`bb lint`) sobre bricks

`scripts/check_rings.clj` resuelve cada namespace a su capa: componentes de
kernel (`base ports graph query trees anchoring projection support action`)
bajo las reglas de módulo de siempre (con los antiguos prefijos
`kimun.kernel.<m>.*` aún reconocidos), componentes `lib` (con el grafo
congelado `lib-deps`, antiguos `kimun.lib.<m>.*` también reconocidos),
`kimun.ops.*` (el componente `ops`; sus namespaces cuyos nombres coinciden
con componentes lib —`ops.models`, `ops.pkg`, `ops.declare`— viven dentro de
`ops` y se exponen como `kimun.ops.interface.*`), y la capa `face` =
bases `kimun.cli.*`/`kimun.http.*`/`kimun.mcp.*` más los componentes `errors`,
`out` y `code-mode`. Orden: kernel < lib < ops < face. `face` solo requiere
`ops`, `face` y el vocabulario de error del kernel (`kimun.base.interface.err`).

## Herramientas

- **`poly` es solo un chequeo estructural JVM** (`~/poly/poly.jar`,
  `poly check` / `poly info`). No construye ni ejecuta nada del producto.
- **Babashka es la puerta**: `bb lint`, `bb test` (completa), `bb oracle`,
  `bb lean`, `bin/kimun include check`, `bb jar` + el jar resultante.
  Todo gate de desarrollo corre con bb sobre los `:paths` de `bb.edn`
  (recursos + `test` + `components/*/src|test` + `bases/*/src|test`).
- **`scripts/poly_move.clj`** es la herramienta de conversión (determinista e
  idempotente): mueve un módulo `src/kimun/<capa>/<módulo>` a su componente,
  genera las interfaces con los vars usados desde fuera, reescribe solo
  código (nunca strings de datos) fuera del componente y actualiza
  `bb.edn`/`deps.edn`/`check_rings`/`check_coverage`/`versions`. Se usó para
  todas las fases; para `face` (bases/componentes compartidos) el movimiento
  fue manual porque las bases no siguen el patrón módulo→componente.
