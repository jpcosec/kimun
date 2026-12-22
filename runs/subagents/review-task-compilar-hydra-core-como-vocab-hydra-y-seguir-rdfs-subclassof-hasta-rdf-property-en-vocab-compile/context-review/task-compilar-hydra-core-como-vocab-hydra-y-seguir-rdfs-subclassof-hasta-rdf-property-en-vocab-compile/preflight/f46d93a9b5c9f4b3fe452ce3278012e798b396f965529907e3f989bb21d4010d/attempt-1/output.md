## REFORMULACION

- **Propósito:** que kimun tenga Hydra Core como estándar de descripción de APIs, sin perder sus propiedades centrales al compilar.
- **Resultado:** `vocab.hydra` generado por `kimun vocab compile` con 42 relaciones (no 25), incluidas `expects`, `returns`, `supportedOperation`, `supportedProperty` y `apiDocumentation`. El compilador debe seguir `rdfs:subClassOf` transitivamente hasta las clases de propiedad. `docs/v2/17-estandares.md` gana la fila de Hydra.
- **Repo:** kimun.
- **Límites:** no se lee JSON-LD en `vocab compile` y no se publica una API con Hydra (tarea posterior). Solo `schema.clj` puede cambiar entre los demás vocabularios.

## AMBIGUEDADES

1. "los conteos de paquetes que fijan los tests de components/pkg y bases/cli" no dice los valores nuevos esperados. Obliga a inventar los conteos.
2. "con sus cuatro columnas: … y estado compilado" no define los valores permitidos de la columna de estado.
3. "solo schema.clj abrevia tres IRI de Hydra con las mismas ternas, y se deja como estaba" no aclara si el diff de `schema.clj` es aceptable o debe revertirse.
4. "es relación … su :kind sale de la clase a la que llega" no dice qué hacer si una instancia alcanza dos clases con `:kind` distintos por caminos diferentes.
5. "fuente … isomorfa al original" no define el criterio de isomorfismo ni cómo verificarlo.
6. "quedan informadas en :lost" y "sources.edn lo dice en :note" no especifican formato ni contenido de esos campos.
7. Done When exige "bb test kimun.rdf.vocab-test en verde", mientras Validation añade `kimun.cli.vocab-test`, `kimun.pkg` y `bin/kimun vocab check`. No está claro cuáles son bloqueantes.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `vocab.cljc`, `vocab_test.cljc`, `sources.edn`, `packages/oa/pkg.edn` (formato de referencia), `docs/v2/17-estandares.md` (§1), `schema.clj`, tests de `components/pkg` y `bases/cli`.
- **Cambios previstos:** modificar `classify-properties` para recorrer `rdfs:subClassOf` con corte de ciclos; añadir `sources/hydra.ttl` (rdflib sobre core.jsonld), `packages/hydra/pkg.edn`, `sources.edn` con `:note`; regenerar `hydra.clj` con `kimun vocab compile` (no editarlo a mano); actualizar conteos y añadir la fila en la tabla de §1.
- **Dependencias:** acceso a `https://www.w3.org/ns/hydra/core` y rdflib para la conversión única.
- **Validaciones futuras:** `bb lint`; `bb test kimun.rdf.vocab-test`; `bb test kimun.cli.vocab-test kimun.pkg`; `bin/kimun vocab check`; revisión de `git diff` para confirmar que solo cambia `schema.clj` en los demás vocabularios.

## FUTURO

- Decidir si la pérdida de `schema:domainIncludes` y `rangeIncludes` (espacio `http://schema.org/` frente a `https://schema.org/`) se acepta, como se propone.
- Decidir si el cambio en `schema.clj` se mantiene o se revierte.
- Publicar la API de kimun con Hydra (tarea posterior, fuera de alcance).
