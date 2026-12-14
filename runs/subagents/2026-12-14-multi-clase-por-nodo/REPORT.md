# Varias clases por nodo: un `isa` afirmado es un binding de tipo

Corte del 2026-12-14. `05-estado` listaba «varias clases por nodo» como pendiente porque `:class`
solo aparecía en hooks y documentos. La causa real: el grafo y `typed-nodes` leían únicamente
`(:type-bindings db)` (lo que registra `:bind-type`, es decir `(type …)` del REPL/sesión), y una
clase afirmada por un lector o por `(isa X Clase)` no llegaba a `:facets :types` ni a
`db/typed-nodes` — nodo con 2 aristas `isa` y `types: []`.

## Hecho

- `src/kimun/kernel/graph/db.cljc`: `isa-binding` (un `isa` afirmado → binding), `type-bindings`
  (los registrados por `:bind-type`, luego los derivados de las proposiciones, uno por
  `[target type]`, el registrado gana) y `typed-nodes` lee esa unión. La relación se reconoce por
  su nombre corto (`isa`, también `app/isa` de un lector).
- `src/kimun/lib/views/graph.cljc`: `db->graph` pasa `db/type-bindings` (antes `vals` de
  `:type-bindings`), así `graph data`/`graph node` muestran todas las clases del nodo.
- `docs/v2/05-estado.md`: la corrección del 2026-12-14 pasa «varias clases por nodo» a lo que ya
  funciona (queda pendiente solo relaciones como nodos y capa G) y actualiza la línea de suite.
- `docs/v2/06-superficies-y-cli.md`: `graph data` documenta que `:types` lista todas las clases.
- Tests: `kimun.kernel.graph.db-test` `a-node-carries-several-classes-one-per-isa-proposition`
  (dos clases, autor del binding, dedupe, facets del grafo, filtro por clase); `session-test`
  ajustado (`(isa …)` ahora también es binding: 2 para `Module`).

## Validación (salida real)

- Proyecto de prueba con dos lectores (`(isa id Task)`, `(isa id Doc)`): `kimun graph node nota-1`
  → `"types": ["Doc", "Task"]`; `kimun eval --read-only '(typed)'` → `Task` y `Doc` sobre `nota-1`.
- `bb test` completo (pod y venv enlazados read-only; enlaces retirados después):
  `{:test 852, :pass 8281, :fail 0, :error 0, :namespaces 140}` (`full-test.txt`).
- `bb lint`: 166 archivos, 27 paquetes; versions ok. `bb oracle`: 14 filas, 0 desajustes.

Nota: mientras quede una sesión residente viva de antes del cambio, la CLI le habla a ella y
responde el código viejo; `KIMUN_NO_RESIDENT=1` (o reiniciar el residente) muestra el nuevo.
