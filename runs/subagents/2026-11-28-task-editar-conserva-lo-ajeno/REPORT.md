# task-editar-conserva-lo-ajeno: informe del ejecutor

> El harness no dejó que el ejecutor escribiera este archivo. Lo guarda el coordinador con lo esencial de su reporte final.

## Qué cambió
- **`kimun.kernel.merge`** (nuevo, anillo 0): `split-lines`, `hunks` (diff de Myers) y `merge3`.
  - Devuelve `{:merged}` si la fusión es limpia, o `{:conflicts [{:base-from :base-to :ours :theirs}]}`.
  - Hay choque si dos rangos se cruzan, si una inserción cae dentro de un rango o si hay dos inserciones distintas en el mismo punto.
  - Si los dos lados hicieron el mismo cambio, se aplica una sola vez.
- **`authoring/save-document!`** acepta `:base`.
  - Con el hash vigente escribe como antes.
  - Con hash viejo y `:base` hace `merge3(base, lo propio, el disco)`: si no hay choques escribe con `:merged true`; si los hay lanza `authoring/conflict` con `:conflicts` y no escribe.
  - Sin `:base`, da el conflicto de antes.
  - Siempre comprueba las declaraciones sobre el texto que va a escribir.
- **SDK**: `write-file!` y `save-blocks!` pasan `:base`. `declare-add!` con hash viejo agrega la forma al texto actual del disco (respuesta `:merged true`); si el archivo ya no se lee, devuelve `declare/*` y no escribe.
- **Bridge**: recibe `base`, que tiene que ser string.
- **Web**: `AuthorWorkspace` envía `base` y actualiza la base y el hash con cada respuesta. Muestra un aviso cuando hubo fusión y una lista de choques con «Tu versión» y «En el disco». En `RelationDialog` se quitó el flujo de 409.

## Tests
- Nuevos:
  - `merge_test`: 5 tests, 13 aserciones.
  - `sexpr_sdk_test`: `stale-saves-with-base-merge-or-show-the-clash`.
  - Bridge: `test_stale_save_with_base_merges_or_answers_the_clash`.
  - vitest del cliente.
  - e2e de Autoría: un párrafo distinto se fusiona; el mismo párrafo choca y no se escribe.
- Ajustados por el cambio de comportamiento pedido:
  - `authoring-writes-reject-stale-expected-hash`: ahora `declare-add!` agrega en vez de fallar.
  - Test 409 del bridge: el declare ahora responde 200 con `merged`.
  - `relation.spec.js`: ya no hay 409 ni Recargar.

## Resultados
- lint: 137 archivos.
- Comando dirigido: 14 tests, 126 aserciones.
- 21 namespaces más: 171 tests, 1256 aserciones, 0 fallas.
- bridge: 18. vitest: 160. build: ok. e2e: 11.
- Mutaciones M1 a M7: todas detectadas.

## Decisiones (aceptadas por el coordinador)
- Los cambios contiguos se fusionan sin choque: la línea vecina es otra parte, y el principio pide choque solo si se tocó lo mismo. Git, en cambio, los marca como conflicto.

## Límites
- Una aserción del caso «archivo que ya no se lee» no prueba el camino nuevo, porque el error salta al cargar la sesión.
- Con bloques sobre archivos no canónicos, la recomposición cuenta como cambio propio.
- Entre comprobar y escribir no hay atomicidad.
- `/api/author/save` de la superficie HTTP en Clojure no lee `base`.
- `\r` no se normaliza.
