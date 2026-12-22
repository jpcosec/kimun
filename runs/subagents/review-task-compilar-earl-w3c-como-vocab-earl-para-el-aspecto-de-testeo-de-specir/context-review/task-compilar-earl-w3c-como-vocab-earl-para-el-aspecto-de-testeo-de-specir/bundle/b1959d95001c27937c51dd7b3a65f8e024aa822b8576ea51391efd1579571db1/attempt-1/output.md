## REFORMULACION

- **Propósito:** que kimun traiga `vocab.earl` (W3C EARL) compilado, como los demás vocabularios, para el aspecto de testeo de specIR.
- **Resultado:** `earl.clj` generado por `kimun vocab compile`; `sources/earl.ttl` leído de la fuente con base `http://www.w3.org/ns/earl`; entradas en `sources.edn` y `packages/earl/pkg.edn`; un test que verifica los términos; los conteos de paquetes de dos tests suben en uno; una fila EARL en `docs/v2/17-estandares.md` §2.
- **Repo:** `kimun`.
- **Límites:** no se toca el compilador ni se usa EARL para los resultados de tests de kimun. Depende de `task-compilar-hydra-core-como-vocab-hydra-...`.

## AMBIGUEDADES

1. "Igual que vocab.hydra" (Implementation Path). El TaskDoc no indica el estado de la tarea de la que depende (`depends_on`). Sin ese dato no se sabe si el patrón de Hydra ya existe en el repo para copiarlo.
2. "bin/kimun vocab check carga vocab.earl y compara sus ternas con la fuente por isomorfía de grafos". No dice si "la fuente" es la URL remota o `sources/earl.ttl`, ni si hay red disponible. Obligaría a elegir una de las dos.
3. "bb test kimun.cli.pkg-test kimun.cli.vocab-test kimun.pkg". Scope solo nombra `bases/cli/test/kimun/cli/pkg_test.cljc`. No hay ruta para `kimun.cli.vocab-test` ni para `kimun.pkg`, así que habría que inventarlas.
4. "los conteos de paquetes ... que suben en uno". No da los valores actuales. Habría que medirlos, o asumirlos, para saber el valor final.
5. "guion en la columna de lo que reemplaza". No dice qué reemplaza EARL en la tabla de estándares. Obligaría a inventar el contenido de esa celda.
6. "owlversionInfo queda informada en :lost". No define el formato de `:lost` en `sources.edn`. Habría que inventar la estructura.

## DRY-RUN

Hipotético; no ejecutado.

- **Lecturas:** el TaskDoc; `resources/kimun/vocab/`; `packages/hydra/pkg.edn`; `sources.edn`; `vocab_test.cljc`; `resolver_test.cljc`; `pkg_test.cljc`; `docs/v2/17-estandares.md` §2.
- **Cambios previstos:** crear `sources/earl.ttl` con rdflib; añadir la entrada en `sources.edn` con `:note` y `:lost`; crear `packages/earl/pkg.edn`; generar `earl.clj` con `kimun vocab compile` (sin editarlo a mano); actualizar `kimun/vocab.clj` (compiled-from); añadir la verificación de términos en `vocab_test.cljc`; subir en uno los conteos de los dos tests; añadir la fila en `docs/v2/17` §2.
- **Dependencias:** tarea de Hydra cerrada; rdflib disponible para generar el `.ttl`, lo cual no está declarado.
- **Validaciones futuras:** `bb lint`; `bb test kimun.rdf.vocab-test`; `bb test kimun.cli.pkg-test kimun.cli.vocab-test kimun.pkg`; `bin/kimun vocab check`.

## FUTURO

- Decide un humano qué contenido va en la celda "lo que reemplaza" de EARL en `docs/v2/17`.
- Decide un humano si se acepta la cabecera OWL tal como se publica (`owlOntology`, `owlversionInfo`) o si se corrige.
- Otro nodo fija los valores actuales de los conteos antes de sumarles uno.
