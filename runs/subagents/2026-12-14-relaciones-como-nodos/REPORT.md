# Relaciones como nodos: `prop:<id>` es un nodo del grafo y reifica su tripleta

Corte del 2026-12-14. `05-estado` seguía listando «relaciones como nodos» como inexistente. La
mitad ya existía y estaba sin documentar; la otra mitad se implementó aquí.

## Lo que ya existía (comprobado con el binario en un proyecto de prueba)

- Una proposición se nombra `prop:<id>` en una declaración (también en otro archivo) y desde un
  lector: `(about-prop prop:9360c2…. Architecture)` sale como
  `{:r "app/about-prop" :a {:proposition "9360c2…"} :b {:term "Architecture"}}`.
- `kimun graph node prop:<id>` → `kind: proposition`, con lo que se dice de ella; y
  `kimun declare about --proposition ID` devuelve `proposition-record`.

## Lo que faltaba y se hizo

- `src/kimun/lib/views/graph.cljc`: `reify-proposition-nodes` — un nodo `proposition` del grafo
  recibe las aristas de la tripleta que reifica: `vocab.rdf/subject`, `vocab.rdf/predicate` y
  `vocab.rdf/object` (la misma reificación que la proyección RDF declara con `rdf:Statement`).
- Antes: `graph node prop:<id>` solo mostraba las proposiciones *sobre* ella; su propio
  `svc.web -> svc.api` no aparecía.
- `docs/v2/05-estado.md`: la corrección 2026-12-14 retira «relaciones como nodos» de lo que no
  existe (queda solo la capa G, pendiente de `D-G`) y actualiza la línea de suite.
- `docs/v2/06-superficies-y-cli.md §3`: `graph data` documenta el nodo `prop:<id>` y sus aristas.
- Test: `kimun.lib.views.graph-test/ a-proposition-named-as-a-term-is-a-node-that-reifies-its-triple`.

## Validación (salida real)

- Proyecto de prueba (dos lectores, una declaración en otro archivo):
  `graph node prop:9360c2…` → `kind: proposition`; `out`:
  `('Architecture', app/about-prop) (svc.web, vocab.rdf/subject) (app/depends-on, vocab.rdf/predicate) (svc.api, vocab.rdf/object)`.
- `bb test` completo (pod y venv enlazados read-only; enlaces retirados después):
  `{:test 853, :pass 8285, :fail 0, :error 0, :namespaces 140}` (`full-test.txt`).
- `bb lint`: 166 archivos, 27 paquetes; versions ok. `bb oracle`: 14 filas, 0 desajustes.
