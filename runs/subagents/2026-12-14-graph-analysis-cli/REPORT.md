# `graph path|order|components|similar` al CLI (ya estaban en el SDK)

Corte del 2026-12-14, sobre `0986891b`. El SDK tenía `graph-path`, `graph-order`,
`graph-components` y `graph-similar` (`ops/sdk/graph.cljc`, documentados en el catálogo), pero
el grupo `kimun graph` no los exponía. Se agregaron cuatro subcomandos sobre esas funciones,
con la misma sesión viva y `eval-ro` que los demás:

- `graph path FROM TO [--relation R] [--directed]` → `{:from :to :path [ids] :length n}`
  (`:path` nil si no hay); `--directed` nuevo en `specs.cljc`.
- `graph order [--relation R]` → `{:layers [[ids] …] :order [ids]}` (ciclo ⇒ `graph/cycle`).
- `graph components [--relation R]` → `{:components [[ids] …] :isolated [ids]}`.
- `graph similar ID [--relation R] [--limit N]` → `{:node id :similar [{:id :shared}]}`.

Actualizados el `--help` (línea del grupo), la lista `known` probada en `graph-test` y la
documentación viva de `06 §3 graph` y la fila de `18` de `GraphSnapshot`.

## Validación

- `directed.txt`: `graph-test` + `main-test`, 26 pruebas, 498 aserciones, 0 fallos (incluye
  las pruebas nuevas de path/output dirección, order, components y similar).
- `lint.txt`: `bb lint`, 166 archivos, 27 paquetes, ok.
- `help-line.txt`: `kimun --help` lista los cuatro subcomandos.
