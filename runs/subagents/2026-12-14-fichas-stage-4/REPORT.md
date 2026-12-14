# Fichas: un término con contenido y sin ancla, relacionado con una región anclada

Corte del 2026-12-14. Etapa 4 de `docs/v2/drafts/plan-producto.md` (fichas; `graph.*` sobre
proposiciones; `declare about` por una proposición como término). No hizo falta código nuevo:
una ficha ya se escribe como cualquier término, con proposiciones de contenido que la nombran y
sin `(at …)`; relacionarla con una región anclada es una proposición cuyo otro extremo es
`(at archivo LOCALIZADOR)`. Faltaba fijarlo con una prueba.

## Qué se añadió

`test/kimun/lib/declare/ficha_test.cljc` (2 pruebas, 12 aserciones):

- `a-ficha-is-a-term-with-content-and-no-anchor`: declara `(title visita-ficha "…")` y
  `(note visita-ficha "…")` (contenido, sin ancla) y `(about (at "doc.md" ["Visita"])
  visita-ficha)`. `propositions/about` del término devuelve las dos proposiciones de contenido
  —ninguna con `{:anchor …}` en sus extremos— y la relación, con el ancla al otro lado
  (`:side :b`, `:other {:term …}`, `:path "doc.md"`).
- `the-region-finds-the-ficha-and-the-anchor-resolves`: `propositions/about-path "doc.md"`
  devuelve la fila `:via :anchor` cuyo `:other` es la ficha; `declared/states` resuelve el ancla
  `["Visita"]` (`:status :resolved`, líneas `[0 3]`) y `turtle/resolved-anchors` da el texto
  íntegro de la región.

Lo demás de la etapa ya estaba y está cubierto: proposiciones como término y `declare about
--proposition` (un nivel) en `test/kimun/lib/declare/propositions_test.cljc`; `graph.*` sobre las
proposiciones de un proyecto en `test/kimun/ops/graph_ops_test.cljc` (`graph-order`,
`graph-cycles`, `graph-path` sobre declaraciones).

## Validación

- `directed.txt`: `kimun.lib.declare.ficha-test`, 2 pruebas, 12 aserciones, 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límites

- La prueba usa declaraciones, no lectores: una ficha leída por un lector sigue la misma forma
  (el lector emite proposiciones con el término como `:a` o `:b`), pero eso no se cubre aquí.
- No se añadió azúcar `(ficha …)`: no hay decisión de diseño que la pida; el patrón es el que la
  prueba fija.
