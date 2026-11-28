# task-notaciones-de-specir-en-kimun: informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor. El coordinador lo guarda con el contenido de su reporte final; cambió la forma, no los hechos.

## Archivos

- **`src/kimun/plugins/notation.cljc`** (nuevo): carga, la gramática `where`, las plantillas, `resolve-view` y `fragments`. Errores tipados: `:notation/unknown`, `:notation/invalid` y `:notation/no-glyph`.
- **`resources/kimun/notations/*.edn`**: las 8 notaciones de spec2viz portadas con los mismos ids, campos y orden, más `mindmap` y `hierarchy`.
- **`resources/kimun/palettes/default.edn`**.
- **`src/kimun/plugins/sexpr_sdk.cljc`**: `(notations)` y `(render-view x [notation])`. Las notaciones del proyecto se leen de `kimun/notations/*.edn` y reemplazan a la builtin del mismo nombre.
- **`session.cljc` y `errors.cljc`**: el espacio de error `notation`. `notation/unknown` sale con exit 1 y el resto con exit 3.
- **Bridge**:
  - `GET /api/notations`.
  - `POST /api/view` acepta `notation`.
  - `spec` y `view` juntos dan 400 `view/invalid`.
  - `notation/unknown` da 404, `notation/invalid` da 400 y `no-glyph` da 422.
- **Cliente**: `notations()` y `renderView(spec, notation)`.
- **Tests**: `notation_test.cljc` (7 tests), 1 test del bridge y 2 de vitest.

## Cómo se resuelve una vista

- **Mapa aplanado de cada nodo**: `{:id :title :label :kind :type :types :contains :root}`. Las claves propias del nodo siempre ganan.
- **`where`**: `has`, `nonempty` y `=`, unidos solo por ` and `.
- **Plantillas**: siguen el contrato §4.
- **Links**: se calzan en este orden: exacto calificado, nombre, ancestro más largo y `*`. Lo que no calza va a `skipped`.
- **Contención**: un `:parent` se dibuja como link nest de `contains` solo en hierarchy o en una notación que tenga ese link nest.
- **hierarchy**: los groups se dibujan como contenedores.
- **mindmap**: el foco va como raíz, sin puntas en los links.
- **Estilo**: sigue el contrato §13.

## Validación

- `bb lint`: ok, 134 archivos.
- notation-test: 7 tests, 118 aserciones.
- views-test: 7 tests, 48 aserciones.
- Corrida mixta de 22 namespaces: 144 tests, 1240 aserciones, 0 fallas.
- pytest del bridge: 13 pasan.
- vitest: 45 pasan.
- `include check`: exit 0.
- Smoke: `(render-view {:hierarchy "ring"} "hierarchy")` da 6 nodos y 5 links nest.
- Mutaciones: cada una de las 7 hace fallar al menos un test, y el árbol quedó idéntico después de cada una.

## Decisiones (aceptadas por el coordinador)

1. **Sin `:semantics` en el mapa aplanado.** `view-data` no la expone. Por eso `has(initial)` y `has(final)` nunca se cumplen hoy, y las marcas initial y final de statechart y activity quedan vacías. Exponer semantics en `view-data` queda pendiente.
2. **El `:relation` de salida es la relación calificada de la arista**, con `:relation_type` = el nombre. Python, en cambio, pone la del link.
3. **Los valores de layout son strings.** `:order` es la posición de la arista en `view-data`.
4. **Una notación inválida del proyecto hace fallar `(notations)`.**
5. **`fragments` siempre es `[]`**, porque las aristas de kimun no traen `data.group`.
6. **No se compara `diagram_type`.**

## Límites

- `io/resource` no se probó dentro del jar, y las e2e no se corrieron. El coordinador corre la suite completa y las e2e.
