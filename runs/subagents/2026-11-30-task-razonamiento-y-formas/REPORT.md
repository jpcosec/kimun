# REPORT — `task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador`

## Resumen de cambios

- **Adaptador semántico (`adapters/semantic/kimun_semantic/ops.py`)**:
  - `reason_op`: clausura deductiva con `owlrl.DeductiveClosure` (`OWLRL_Semantics` / `RDFS_Semantics`, `axiomatic_triples=False`), excluyendo nodos anónimos creados por `owlrl`, sujetos literales y términos RDF/RDFS/OWL/XSD ausentes en la entrada; serializado vía `Graph.serialize(format="nt")` ordenado.
  - `validate_op`: validación con `pyshacl.validate(inference="none", advanced=True)`, resolviendo `source_shape` al `sh:NodeShape` contenedor cuando `pyshacl` reporta un `BNode` de `sh:property`.
  - Protocolo `SemanticEngine` extendido en `src/kimun/lib/rdf/{engine,process}.cljc` + pruebas en `adapters/semantic/tests/test_reason_validate.py`.
- **`vocab.sh`**: descargado desde `https://www.w3.org/ns/shacl.ttl` (sha256 `0e5d8aea0eab98a072d4a02faaee1ee914ec99eab2ca473429726faed4a13f69`) en `resources/kimun/vocab/sources/sh.ttl`, compilado a `resources/kimun/vocab/sh.clj` (0 pérdidas), registrado en `resources/kimun/vocab/sources.edn`, `kimun/vocab.clj` y `resources/kimun/vocab/packages/sh/pkg.edn` (19 paquetes totales).
- **Jerarquía por puntos como `rdfs:subClassOf` calculado (`src/kimun/kernel/graph/hierarchy.cljc`)**:
  - Retiradas `ancestors-of` y `matches-term?` de `kimun.kernel.graph.types`.
  - Toda consulta de ancestros/descendientes en `db.cljc`, `datalog.cljc` (con regla/predicado `subclass*`), `typing.cljc`, `views/{graph,views}.cljc` y `propositions.cljc` pasa por `hierarchy`.
  - Al cargar proyectos, `session.cljc` materializa `(vocab.rdfs/subClassOf T padre)` con `:how :calculated :by "kimun dotted-hierarchy"` en contexto `kimun.hierarchy` (excluidos de las aristas visuales de `views.graph/db->graph`).
  - Límite de 511 B de Datalevin LMDB protegido con hash SHA-256 en `datalog/node-entity-id` para literales/colecciones largas.
- **Razonamiento y correcciones (`src/kimun/lib/rdf/reason.cljc`, `src/kimun/ops/sdk.cljc`)**:
  - `(reason)` / `(reason {:profile :rdfs|:owlrl})` recalcula los hechos en `kimun.reasoned` retractando (`:retract-by`) los previos de `"owlrl "`.
  - `(correct! prop-id reason)` persiste `(correction prop:<id> reason)` en `kimun/corrections.clj` y evita re-afirmaciones futuras; `arg-form` en `declare.cljc` y `session.cljc` resuelve relaciones locales/referidas usadas como argumento (`(rdfs/domain writes Author)` → `ctx/writes`).
- **Formas SHACL y rechazo por hook (`src/kimun/lib/rdf/{turtle,shapes}.cljc`, `declare.cljc`, `session.cljc`, `sdk.cljc`)**:
  - `def-type` proyecta `<T.shape>` (`sh:NodeShape`, `sh:targetClass`, propiedades para `:non-blank?`, `:min-length`, `:max-length`, `:pattern`, `:kind`).
  - Sintaxis directa `(sh/NodeShape S {sh/targetClass ... sh/property [...]})` soportada en `declare` y `session`.
  - `(validate-shapes)` / `(validate-shapes shape-name)` devuelven hallazgos `sh:ValidationResult` mapeados a referencias de Kimun; `(shape-violations ctx shape-name)` disponible en hooks `:before-write` `:reject`.

## Desviaciones deliberadas y ajustes a pruebas existentes

1. **Capa de gramática en memoria (`reason/grammar-db`)**: en lugar de cargar `vocab.{rdf,rdfs,owl,prov,sh}` en cada sesión vacía (chocaría con los contratos de sesión vacía sin `:sources` y el tamaño en LMDB), `reason` y `validate-shapes` superponen una sesión en memoria con los 5 vocabularios gramaticales al compilar TriG/Turtle y al mapear IRIs de vuelta. Documentado en `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md` §5.5.
2. **Retrocompatibilidad de `check-types` / `type-report`**: conservan las claves `:ok? :checked :valid :invalid :results` consumidas por `kimun-web` y `bridge`, y añaden la clave `:shacl` con la salida de `(validate-shapes)`. Documentado en §5.6.
3. **Pruebas ajustadas**:
   - `test/kimun/kernel/graph/db_test.cljc` (líneas 29–39): actualizado de `types/ancestors-of` / `types/matches-term?` a `hierarchy/ancestors` / `hierarchy/descends?`.
   - `test/kimun/lib/session/session_test.cljc` (línea 75): adaptado para distinguir las 2 proposiciones `:declared` de la proposición `:calculated` `(vocab.rdfs/subClassOf Module.src Module)`.
   - `test/kimun/lib/rdf/turtle_test.cljc` y `golden-session.trig`: `def-type Person` ahora proyecta su `sh:NodeShape` (`Person.shape`) con `@prefix sh:` sin entrada `:type-spec` en `:lost`.
   - `test/kimun/face/cli/pkg_test.cljc` y `test/kimun/lib/pkg/resolver_test.cljc`: conteo de paquetes integrados actualizado de `18` a `19` por la incorporación de `vocab/sh`.

## Evidencias en este directorio

- `reason.json`: salida de `./bin/kimun eval -- '(reason)'` sobre este repositorio.
- `validate-shapes.json`: salida de `./bin/kimun eval --read-only -- '(validate-shapes)'` sobre este repositorio (`conforms: true`).
- `check-types.json`: salida de `./bin/kimun eval --read-only -- '(check-types)'` con hallazgos Clojure + `:shacl`.
