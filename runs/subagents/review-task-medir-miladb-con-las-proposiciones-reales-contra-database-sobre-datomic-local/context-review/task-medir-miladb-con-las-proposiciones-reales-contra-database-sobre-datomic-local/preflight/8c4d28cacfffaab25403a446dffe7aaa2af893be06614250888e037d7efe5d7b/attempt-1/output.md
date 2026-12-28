## REFORMULACION
- **Propósito:** decidir si MilaDB (commit 2c9fe40) sirve como motor del grafo contextual, frente a Datomic Local.
- **Resultado:** borrador `docs/v2/drafts/evaluacion-miladb.md` con comando y salida de cada medida, tabla comparada con Datomic Local y una recomendación (adoptar, esperar con condiciones o descartar).
- **Repo:** kimun. Las mediciones se hacen en una copia temporal de MilaDB; los scripts van en `runs/research/2026-12-28-miladb`.
- **Límites:** no tocar código del producto, `deps.edn`, `versions.edn` ni componentes; no escribir adaptador.

## AMBIGUEDADES
1. «Clonar MilaDB (commit 2c9fe40) en un directorio temporal»: no hay URL de origen ni ubicación de la copia. Obligaría a inventar la fuente.
2. «Extraer las proposiciones reales como en la prueba de Datomic»: no se describe el método de extracción ni el subconjunto del repo. Obligaría a inventar el corpus.
3. «cargarlas con el mismo esquema»: el esquema de `diseno-database-datomic.md` no está en el input. Obligaría a inventar atributos.
4. «las cinco consultas (count-by-rel, join-anchor, two-hop, declared, not-clause)»: no se definen ni se indica dónde está `graph-query`. Obligaría a inventar la semántica.
5. «Un borrador con las mismas medidas de diseno-database-datomic.md»: solo aparecen tres cifras (4–7 s, 1 GB, 4096 caracteres). La lista completa de medidas es desconocida.
6. «tabla comparada con Datomic Local»: no se dice si las cifras de Datomic se toman del documento o se vuelven a medir.
7. «StackOverflow en una regla recursiva grande» y «un caso mínimo»: «grande» y «mínimo» no tienen criterio. Obligaría a inventar el umbral.
8. «reabrir en otro proceso» y «dos procesos a la vez»: no hay protocolo ni criterio de éxito.
9. «adoptar, esperar (con qué condiciones) o descartar»: no hay umbrales para elegir.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** `PRELIMINAR.md` y `diseno-database-datomic.md`.
- **Cambios previstos:** copia temporal de MilaDB, scripts en `runs/research/2026-12-28-miladb` y el borrador `docs/v2/drafts/evaluacion-miladb.md`.
- **Mediciones:** carga, cinco consultas con comparación de filas, regla recursiva, pull, retract, with, as-of, history, reapertura, dos procesos, RSS y tamaño en disco.
- **Dependencias:** acceso a MilaDB y a Datomic Local, y `bb` instalado.
- **Validaciones futuras:** `test -f` y `bb lint`. La validación actual solo comprueba que exista el archivo, no que cada medida tenga comando y salida, aunque «Done When» lo exige.

## FUTURO
- Un humano debe fijar los umbrales de adoptar, esperar o descartar, y la decisión final.
- Un humano debe autorizar la fuente exacta de MilaDB y la ubicación de la copia.
- Un humano debe decidir si Datomic se vuelve a medir o se toma del documento.
- Un humano debe ampliar la validación para exigir las salidas de las medidas.
- El contrato de `kimun.database.interface` (publish!, with-ops, q, pull) no está en el input; lo debe producir otro nodo.
