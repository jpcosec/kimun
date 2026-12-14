# `vocab check` mandaba al lugar equivocado cuando el vocabulario está pero no declarado

No commit. Archivos: `src/kimun/ops/vocab.cljc`, `test/kimun/face/cli/vocab_test.cljc`
(+1 test).

## La reproducción

En un proyecto limpio:

```
kimun vocab compile v.ttl --prefix ex --iri http://example.org/   -> ok, escribe
                                                                    resources/kimun/vocab/ex.clj
kimun vocab check                                                 -> vocab/missing:
   "no compiled vocabularies found in resources/kimun/vocab/"
```

El archivo **está** ahí. Lo que falta es su entrada en `sources.edn`: `check` sin argumento
globa los `.clj` y luego filtra por el manifiesto (`vocab.cljc:292-297`), mientras que
`compile` escribe el `.clj` y no registra el prefijo. Con el prefijo explícito
(`vocab check ex`) sí se comprueba — por eso el test que existía no veía el problema.

## El cambio (mensaje, no comportamiento)

Se distinguen las dos ausencias. Con `.clj` presentes y ninguno declarado:

```
:type vocab/missing
:msg  no compiled vocabulary is declared in resources/kimun/vocab/sources.edn
      (compiled and not registered: ex); add them to the manifest or run `vocab check PREFIX`
:data {:compiled ["ex"]}
```

Con el directorio vacío sigue diciendo lo de antes. El comportamiento de `check` no cambia.

## Test nuevo

`a-compiled-vocabulary-that-is-not-in-the-manifest-says-so`: compila un vocabulario, corre
`vocab check` sin prefijo y fija el tipo, que el mensaje nombre `sources.edn`, `:data` con el
prefijo compilado, y que `vocab check mini` con prefijo sigue verde.

## Validación

| check | result |
|---|---|
| `bb test kimun.face.cli.vocab-test` | 4 tests, 25 assertions, 0 failures |
| `bb lint` | rings and docstrings ok: 166 files, 27 packages |
| `bb test` (completa) | **830 tests, 7891 assertions, 0 failures, 0 errors**, 140 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |

Queda para el dueño si `vocab compile` debería registrar el prefijo en `sources.edn`; eso sí
es comportamiento (`compile` escribiría un segundo archivo), y por eso no lo toco.

Log: `validation.log`.
