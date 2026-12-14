# Un store v1 que no se puede abrir ya no es un fallo «inesperado»: exit 70 → 5

No commit. Archivos: `src/kimun/face/errors.cljc` (+4), `test/kimun/face/errors_exit_test.cljc`
(nuevo, 11 aserciones).

## El defecto

`stores ingest --from-v1 /nonexistent` contestaba

```
{"ok": false, "error": {"type": "ingest/unreadable-store", …}, "exit": 70}
```

70 es «cualquier otra cosa»; la tabla de `docs/v2/06` §1 dice que **5 es error de store**. El
comando ya nombraba el error correctamente (`:ingest/unreadable-store`, y su docstring dice que
es *el único error duro*); lo que faltaba era la fila en el mapa de códigos: `:ingest/*` no
estaba en `exit-by-namespace`, así que caía en el 70. Un consumidor que decide si reintentar
leyendo `:exit` veía «inesperado» donde el comando decía «no es un store».

## El cambio

`src/kimun/face/errors.cljc`: `"ingest" 5` en `exit-by-namespace`, con el porqué escrito al
lado. Verificado en proceso fresco (el residente del checkout sigue sirviendo el código viejo,
la misma trampa que documenté en `06 §resident`):

```
:type ingest/unreadable-store  :exit 5
```

## Un test nuevo para la tabla entera

`test/kimun/face/errors_exit_test.cljc` fija el contrato completo —`nil`→0, `*/missing`→1,
`*/ambiguous`→2, rechazo→3, `store/busy`→4, `store/corrupt`→5, `cli/usage`→6,
`plan/rejected` con `:capability`→7 y sin él→3, lo demás→70— y el caso concreto del ingest.
Antes **no había ningún test de `exit-for`**: la tabla era contrato sin guardián.

## Validación

| check | result |
|---|---|
| `bb test kimun.face.errors-exit-test` | 2 tests, 11 assertions, 0 failures |
| `bb lint` | rings and docstrings ok: 166 files |
| `bb test` (completa) | **825 tests, 7828 assertions, 0 failures, 0 errors**, 140 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |

Log: `validation.log`.
