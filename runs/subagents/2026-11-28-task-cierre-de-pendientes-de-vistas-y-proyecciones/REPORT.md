# task-cierre-de-pendientes-de-vistas-y-proyecciones: informe del ejecutor

> El harness no dejó que el ejecutor escribiera este archivo. Lo guarda el coordinador con el texto de su reporte final, en forma resumida.

## Qué cambió

1. **`kimun view export` comprueba la vuelta.** Llama a `export-check` dentro de la misma sesión. El envelope trae `:projection` con `:lost`; sin `--out` trae también `:yaml` (`core_plugins.cljc`).
2. **`render-view` trae `:looked`** con las mismas claves que `view-data`. NotationView lo muestra en la línea «Miré: …», armada por una función pura nueva, `notationLooked`.
3. **Hay una sola referencia canónica.** `graph-db/node->ref` delega en `declared-anchors/endpoint-ref` y se borró la copia duplicada. Los literales conservan `lit:`.
4. **Datalog ve el origen.** `:proposition/how` (keyword) y `:proposition/by` (string) entran en `kimun-schema` y en `db->tx-data` y `db->datoms`.
5. **e2e del hover del documento:** verifica que aparezca «declarada (sin autor)».

## Tests

- **spec_export_test**, en la CLI:
  - con `--out`, la proyección viene completa;
  - sin `--out`, trae el `:roundtrip`;
  - en `uml-class`, `:lost` lista dos `contains`.
- **notation_test**: `:looked` en las diez notaciones y en el proyecto.
- **datalog_test**: `propositions-say-how-they-are-known-and-by-whom`.
- **graph_db_test**: sin cambios.
- **vitest**: `notationLooked`.
- **e2e**: `notation.spec.js` comprueba la línea «Miré»; `document.spec.js`, la procedencia.
- **Ajustado:** `section-11-keys`, porque la respuesta trae la clave nueva `:looked`.

## Números

| Prueba | Resultado |
|---|---|
| lint | ok |
| dirigidos | 29 tests, 254 aserciones |
| con 22 namespaces más | 200 tests, 2043 aserciones, 0 fallas |
| bridge | 19 |
| vitest | 165 |
| build | ok |
| e2e | 12 |

Las cuatro mutaciones fueron detectadas.

## Desvíos

- `node->ref` ahora devuelve el string canónico; su único llamador es `node-id`.
- Se agregó una aserción a `e2e/notation.spec.js`.

## Pendientes

- «observada (lectura…» no tiene e2e, porque el fixture no tiene ninguna lectura.
- `:parent-how` no se muestra en la web.
