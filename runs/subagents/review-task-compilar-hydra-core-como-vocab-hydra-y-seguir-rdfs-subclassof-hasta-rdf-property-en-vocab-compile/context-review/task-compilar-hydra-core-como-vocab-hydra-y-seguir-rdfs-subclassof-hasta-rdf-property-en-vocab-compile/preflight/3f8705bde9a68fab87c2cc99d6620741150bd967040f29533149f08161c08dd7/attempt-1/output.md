## REFORMULACION

- **Propósito:** que `kimun vocab compile` sobre Hydra Core produzca `vocab.hydra` con 42 relaciones, incluidas las cinco centrales (expects, returns, supportedOperation, supportedProperty, apiDocumentation), siguiendo `rdfs:subClassOf` hasta las clases de propiedad de RDF/OWL.
- **Resultado:** `classify-properties` transitivo y sin ciclos; `sources/hydra.ttl` (core.jsonld convertido una vez con rdflib); `hydra.clj`, `pkg.edn` y `vocab.clj` regenerados; test nuevo; fila de Hydra en `docs/v2/17-estandares.md` §1, tras la de DCAT.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), componente `rdf` y recursos `vocab`.
- **Límites:** no incluye leer JSON-LD en vocab compile ni publicar una API Hydra desde `kimun serve`. Las pérdidas de `schema:domainIncludes`/`rangeIncludes` se aceptan y se registran en `:lost`.

## AMBIGUEDADES

1. "una subclase de una de las 12 clases de property-class-iris": el input no enumera esas clases. Para implementarlo habría que inventar la lista o leerla de código no provisto.
2. "42 relaciones (no 25)": no define qué cuenta como relación (¿clases?, ¿Links y TemplatedLinks?). Sin ese criterio, la aserción "hydra.clj declara 42 relaciones" no es verificable.
3. "sigue rdfs:subClassOf de forma transitiva… sin caer en ciclos": no dice qué pasa si la cadena llega a una clase fuera de las 12, ni si dos caminos dan `:kind` distintos.
4. "isomorfa al original" con "pasada una vez a Turtle con rdflib": no fija versión de rdflib, la fuente exacta ni el criterio de isomorfismo.
5. "con sus cuatro columnas: qué describe, que no cubre CLI ni MCP, y estado compilado": el input nombra solo tres columnas.
6. "solo schema.clj abrevia tres IRI… y se deja como estaba": si la recompilación cambia otros vocabularios, no dice si se revierten ni cómo. Tampoco dice cómo se restaura schema.clj a mano.
7. "bin/kimun vocab check… compara sus ternas con la fuente": no define el criterio de comparación.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** `vocab.cljc`, `vocab_test.cljc`, `sources.edn`, `packages/oa/pkg.edn`, `hydra.clj`, `schema.clj`, `vocab.clj`, `docs/v2/17-estandares.md`, y core.jsonld de Hydra.
- **Cambios previstos:**
  - `vocab.cljc`: recorrido transitivo de `rdfs:subClassOf` con corte de ciclos.
  - `vocab_test.cljc`: casos de subclase directa, transitiva, de `owl:ObjectProperty` y ciclo.
  - `sources/hydra.ttl`, con `:note` en `sources.edn`.
  - `hydra.clj`, `pkg.edn` y `compiled-from` en `vocab.clj`, generados por `vocab compile`.
  - Fila nueva en la tabla §1 de `docs/v2/17`.
- **Dependencias:** rdflib disponible; acceso a w3.org o copia local; resolución de las 12 clases (ambigüedad 1).
- **Validaciones futuras:** `bb lint`; `bb test kimun.rdf.vocab-test`; `bb test kimun.cli.vocab-test kimun.pkg`; `bin/kimun vocab check`; revisión de `git diff` de los demás vocabularios.

## FUTURO

- Decidir la lista de 12 clases y el criterio de "42" antes de implementar (ambigüedades 1 y 2).
- Decidir el criterio de `vocab check` y el manejo del diff de schema.clj (ambigüedades 6 y 7).
- Publicar la API Hydra desde `kimun serve`: tarea posterior.
- Redactar el mensaje de commit y el cierre (`closeout_evidence`: tests, commit).
