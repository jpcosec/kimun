## REFORMULACION
- **Propósito:** que `kimun vocab compile` sobre Hydra Core produzca un `vocab.hydra` utilizable para describir APIs, siguiendo `rdfs:subClassOf` hasta las clases de propiedad de RDF y OWL.
- **Resultado:** 42 relaciones, incluidas `expects`, `returns`, `supportedOperation`, `supportedProperty` y `apiDocumentation`; una fila de Hydra en `docs/v2/17-estandares.md`; test de subclases en verde.
- **Repo:** kimun.
- **Límites:** dentro, `components/rdf` (vocab.cljc y su test), `resources/kimun/vocab` (hydra.clj, sources, pkg), `kimun/vocab.clj`, los conteos de `components/pkg` y `bases/cli`, y `docs/v2/17`. Fuera, leer JSON-LD en vocab compile y que `kimun serve` publique una API Hydra.

## AMBIGUEDADES
1. "una subclase de una de las 12 clases de property-class-iris": el input no enumera esas 12 clases. Obligaría a inventar la lista.
2. "un ciclo de subclases, que se corta y no da relación": no dice si se descarta solo la rama cíclica o toda la clase. Obligaría a elegir.
3. "los conteos de paquetes que fijan los tests de components/pkg y bases/cli": no da los valores nuevos. Obligaría a inventar cifras.
4. Validación: "bb test kimun.cli.vocab-test kimun.pkg" y "bin/kimun vocab check" figuran en Validation, pero Done When pide solo "bb lint y bb test kimun.rdf.vocab-test en verde". No queda claro cuáles son bloqueantes.
5. "con sus cuatro columnas: qué describe, que no cubre CLI ni MCP, y estado compilado": enumera tres. Obligaría a inventar la cuarta.
6. "solo schema.clj abrevia tres IRI de Hydra": no indica qué hacer si otro vocabulario cambia en el git diff. Obligaría a decidir entre aceptar y revertir.
7. "isomorfa al original": no define el criterio de isomorfismo ni cómo verificarlo.
8. El encargo pide "los rituales del Board" y los archivos nombrados, pero el input contiene solo el TaskDoc, con "pills: []", "atoms: []" y "files: []" aunque Scope nombra archivos. Obligaría a suponer el contenido de pkg.edn, schema.clj y docs.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** vocab.cljc, vocab_test.cljc, hydra.clj actual, sources.edn, packages/oa/pkg.edn, schema.clj, docs/v2/17-estandares.md y los tests de components/pkg y bases/cli.
- **Cambios previstos:** (a) classify-properties con recorrido transitivo de subClassOf y detección de ciclos; (b) sources/hydra.ttl generado desde core.jsonld con rdflib; (c) nota en sources.edn; (d) pkg.edn para hydra; (e) regenerar hydra.clj con `kimun vocab compile`; (f) abreviar tres IRI en schema.clj solo si la regla del diff lo exige; (g) actualizar conteos; (h) tests de subclase directa, transitiva, de owl:ObjectProperty y de ciclo; (i) fila en §1 de docs/v2/17.
- **Dependencias:** acceso de red a w3.org, rdflib disponible, y orden parser → compile → conteos.
- **Validaciones futuras:** bb lint; bb test kimun.rdf.vocab-test; bb test kimun.cli.vocab-test kimun.pkg; bin/kimun vocab check; comprobar 42 relaciones con las cinco centrales.

## FUTURO
- Un ejecutor produce los cambios, los resultados de tests y el commit, que closeout exige.
- Un humano decide si el conjunto de pérdidas aceptadas y el conteo 42 son válidos, y cuándo el task sale de `draft`.
