# task-cortar-los-cruces-de-modulo-antes-de-mover

Ejecutor: subagente (Sonnet) en el worktree `kimun-kernel`, rama `feat/kernel-modulos`, commit
`4c7ba1e5`. Reporte guardado por el coordinador a partir del reporte final del ejecutor; el
ejecutor no puede escribir este archivo.

## Los ocho cortes

1. **Puerto Datalevin.** `host.datalevin` ya no requiere `kernel.datalog`.
   - `open-conn` recibe el esquema ya traducido: `(open-conn dir schema opts)`.
   - `sync-kernel-db!` se borró. `engine.session` traduce antes de llamar al puerto
     (`datalog/db->tx-data` y `transact!`, en el `sync-datalevin!` privado).
2. **Grafo y Consulta.** `kernel.db` ya no requiere `kernel.datalog`.
   - `datalog-q` pasó a `kernel.datalog` con el mismo nombre.
   - `pull` quedó como `datalog/db-pull`, porque `datalog/pull` ya existía con otra firma.
   - `db/q` ahora acepta solo patrones como mapa. El `q` del REPL y el de la sesión mandan los
     vectores Datalog a `datalog-q`.
3. **Certeza de las vistas.** `plugins.views` ya no requiere `plugins.support`, y `view-data`
   ya no anota certeza. Esa anotación la agrega la operación `view-data` del SDK
   (`with-certainty`, privada). La salida es idéntica byte a byte: se comparó antes y después
   con hierarchy, focus, query, `render-view` y `certainty`.
4. **graph-db.** Ya no requiere `graph.store` ni `surface.declared-anchors`.
   - `canonical` es ahora una copia privada.
   - `endpoint-ref` está en `kernel.ref`, y lo llaman `declared-anchors`, `generate` y
     `graph-db`.
5. **aligned-spans.** Pasó a `surface.markdown.anchors`, sin reexportarse en `capture`. Es la
   única desviación (ver abajo).
6. **parser-version.** Pasó a `host.treesitter`, y `parse-contract` ya no requiere
   `host.store-cache`. `surface.markdown.ast` nunca lo requería.
7. **seen-baseline.** El SDK ya no requiere `surface.store-io`: lee el puntero con
   `host.seen`. `declare anchors` también lee `seen.edn` aunque no exista `store.edn`; es la
   excepción acordada en la tarea.
8. **authoring partido.** `kimun.plugins.write-seen` tiene `content-hash`, `file-hash`,
   `write-atomic!`, `check-expected-hash!`, `over-seen-version` y `save!`, y no requiere
   `surface.declare`. `authoring` conserva la comprobación de declaraciones y se la pasa a
   `save!` como `:before-write`.

El coordinador comprobó con grep que ningún require eliminado sigue en su namespace de origen.
Las dos menciones que quedan de `kernel.datalog` están en docstrings.

## Desviación

`aligned-spans` recibe ahora el parser de bloques como segundo argumento:
`(anchors/aligned-spans text blocks/parse)`. Se hizo así porque el anillo de
`surface.markdown.*` no puede requerir `surface.models.blocks`. El costo es que cada llamador,
también `declared-anchors`, requiere ahora `models.blocks`.

Decisión del coordinador para la tarea siguiente: `surface.models.blocks`, que es un parser de
bloques de Markdown con tree-sitter y solo requiere `host.treesitter`, va al módulo Árboles
(`kimun.kernel.trees.blocks`). Así Anclaje no depende de una librería.

## Pruebas

- **Agregada:** `the-view-answer-is-annotated-with-certainty-by-the-operation`
  (`sexpr_sdk_test`). Las aserciones de certeza salieron de `views_test`, que ahora comprueba
  que `view-data` no trae certeza. Por eso la suite pasa de 1226 a 1227 tests.
- **Ajustadas:** `declare_anchors_test` (un caso nuevo sin `store.edn`), `datalevin_test`,
  `datalog_test`, `capture_test`, `contract_test`, `parse_contract_test` y `routes_test`.

## Validación

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

| Comprobación | Resultado |
|---|---|
| `bb test` | 1227 tests, 0 fallas |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |
