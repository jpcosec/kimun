## REFORMULACION

- **Propósito:** que Hydra Core entre en kimun como vocabulario compilado, sin perder las propiedades de describir APIs.
- **Resultado:** `kimun vocab compile` sobre Hydra produce `vocab.hydra` con 42 relaciones (no 25), incluidas expects, returns, supportedOperation, supportedProperty y apiDocumentation. `classify-properties` sigue `rdfs:subClassOf` de forma transitiva hasta las clases de propiedad de RDF y OWL, sin ciclos. `docs/v2/17-estandares.md` gana una fila de Hydra.
- **Repo:** kimun. Tipo `task.code`, nodo hoja.
- **Límites:** dentro, `components/rdf` (vocab.cljc y su test), `resources/kimun/vocab` (hydra.clj, sources/hydra.ttl, sources.edn, packages/hydra/pkg.edn), `kimun/vocab.clj` y docs/v2/17. Fuera, leer JSON-LD en compile y que kimun serve publique Hydra.

## AMBIGUEDADES

1. «las 12 clases de property-class-iris»: la lista no aparece en el input; clasificar exigiría inventarla.
2. «isomorfa al original»: no define el criterio de isomorfismo; habría que elegir una comparación.
3. «pasada una vez a Turtle con rdflib»: no dice quién ejecuta rdflib, con qué versión ni cómo encaja en un flujo Clojure.
4. «resultado de Hydra» en `sources.edn`: «lo dice en :note» no indica el texto de la nota.
5. «fila de estándar de API»: no fija columnas ni contenido de la fila.
6. «triples a mano con … un ciclo»: no dice qué debe producir un ciclo (error, corte o ignorarlo).
7. «quedan informadas en :lost»: no define formato ni ubicación de `:lost`.
8. «cargable con expects, returns…» (Done When): ninguna validación lo comprueba; solo figuran `bb lint` y `bb test`.
9. «Los demás vocabularios … no deben cambiar»: no hay comprobación definida; habría que elegir qué comparar.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** vocab.cljc, vocab_test.cljc, sources.edn, packages/oa/pkg.edn (formato), hydra.clj, docs/v2/17-estandares.md y core.jsonld remoto de w3.org.
- **Cambios previstos:** `classify-properties` transitivo con detección de ciclos; test con triples de subclase directa, transitiva, de `owl:ObjectProperty` y de ciclo; `sources/hydra.ttl` por conversión con rdflib; `:note` en sources.edn; packages/hydra/pkg.edn; `hydra.clj` regenerado por `kimun vocab compile`; `compiled-from` en kimun/vocab.clj; fila en docs/v2/17.
- **Dependencias:** acceso de red a w3.org, rdflib, y `kimun vocab compile` operativo. Orden: fuente, luego compile, luego tests.
- **Validaciones futuras:** `bb lint`, `bb test kimun.rdf.vocab-test`. Para Done When, además, contar 42 relaciones con las cinco centrales presentes y comprobar que los demás vocabularios recompilan sin diferencias (esto último no figura en Validation).

## FUTURO

- Quién autoriza el uso de rdflib (Python) en un pipeline Clojure.
- Si las comprobaciones de carga y de no-cambio de otros vocabularios se añaden a Validation.
- Commit y closeout: los hace el coordinador, no el ejecutor.
