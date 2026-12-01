---
sldb:
  by: agent
  at: '2026-12-01T16:54:49Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados.md
- desk/tasks/task-nombres-canonicos-con-skos-y-namespace-por-store.md
- desk/tasks/task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador.md
- desk/tasks/task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl.md
- desk/tasks/task-retirar-kimun-legacy-el-store-viejo.md
- desk/tasks/task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle.md
- desk/tasks/task-manifiesto-pkg-edn-resolver-topologico-por-anillo-y-verificador-pkg-check.md
- desk/tasks/task-resolucion-automatica-de-namespaces-por-ambito-y-unificacion-del-anillo-1.md
- desk/tasks/task-templates-por-anillo-contrato-uniforme-de-proyecciones-y-kimun-pkg-new.md
- desk/tasks/task-empaquetar-sldb-sobre-nucleo-kimun-por-anillos-onto-docs-cli-y-migrate.md
# List of pill-xxx paths
pills: []
# List of ritual-xxx paths
rituals: []
# DAG phases: id, tasks, integration
phases: []
# e.g., system:sldb
tags: []
---

# sldb-refactor-worktree Board

## Purpose

_Explain what this board routes and why it exists._

Legacy board (`docs/v2/12 §1`: `desk/tasks/Board.md` is not editable by the CLI). It routes the
seven tasks promoted from the deskops drawer; keep it in sync by hand until the desk migrates to a
modeled artifact. The planning-era pills and rituals are in `docs/archive/desk/`.

## Notes

_Add short operational notes about the current routed set._

- External oracle for canonical-bytes [closed] - independent canonical-bytes oracle (`scripts/canon_oracle.py`, `bb oracle`).
- Rewrite the pre-v2 spec2viz specs [closed] - pre-v2 `target-*.yml` retired to `docs/archive/architecture/spec2viz/`.
- Contention test for heads commit! [active] - CAS retry and ConflictSet under concurrent writers (`kimun.kernel.heads`).
- ULID monotonicity and clock adapter [active] - time behind the Clock port in `kimun.kernel.ports`.
- Unreachable objects report and GC groundwork [active] - reshaped by the stable store (`docs/v2/12 §1` (Kernel y store, puntos 1 y 6)).
- Node host parity for the v2 kernel [active] - deferred by decision 14 (drawer/UI); `kimun.host.*` if retaken.
- Test coverage and lint tooling for Babashka [active] - lint done (`bb lint`); coverage and JVM run pending.

## Task Details

_Generated from the task references above._

- Compilador de vocabularios Turtle y RDF-XML a contextos Clojure y los vocabularios compilados [draft] - `kimun vocab compile <fuente> --prefix p` escribe un contexto Clojure determinista vocab.<p> en resources/kimun/vocab/<p>.clj, separando propiedades (relation con su clase :object/:datatype/:annotation/ :property) de clases e individuos (términos), con nodos anónimos como términos por huella y listas como vectores, anclado a su fuente por sha256 y comprobado de vuelta por isomorfismo contra la fuente con las pérdidas informadas; los 15 vocabularios medidos más dc, vcard y vann quedan compilados en el repo y se cargan solo cuando una declaración los requiere.
- Nombres canonicos con SKOS y namespace por store [draft] - Un contexto canónico vocab.canon con nombres sin prefijo usables directo en las declaraciones (creator, Person, Organization, title, created, label, …), cada uno unido por skos:exactMatch/closeMatch a los términos de los vocabularios compilados; cada proyecto declara su namespace; la referencia canónica kimun.kernel.base.ref entiende ns:nombre; y ns:nombre resuelve entre stores por los mismos mapeos SKOS.
- Razonamiento OWL RL y formas SHACL por el adaptador [draft] - (reason) proyecta la sesión a TriG, la razona con owlrl en el adaptador y devuelve a la sesión lo deducido como :calculated :by "owlrl <versión>", rehecho desde cero en cada corrida y sin lo que el usuario corrigió; la jerarquía por puntos es rdfs:subClassOf calculado y kimun.kernel.graph.types pierde esa convención; def-type se expande a sh:NodeShape y (validate-shapes) valida con pySHACL dando hallazgos con nombres de sh:ValidationResult; una forma solo rechaza una escritura por un hook de Acción adoptado.
- Modelo de documento como proyeccion de clase y forma SHACL [draft] - Un modelo de documento se declara como clase + sh:NodeShape + reglas de proyección; sus campos salen de sh:property; leer un documento con modelo da proposiciones :observed con las propiedades de la clase; escribirlo pasa por kimun.kernel.projection.write con un compilador determinista Clojure -> Markdown que se comprueba de vuelta; el primer caso son los modelos de tarea y de revisión de deskops con nombres estándar donde calzan.
- Retirar kimun.legacy, el store viejo [draft] - src/kimun/legacy/ y test/kimun/legacy/ dejan de existir: el registro archivo -> documento -> modelo es (isa (files …) Clase), los descriptores son clase + forma + proyección, fields set es escribir la proyección, y lo que rehace git (revisiones, planes, árbol de rutas, huellas por archivo, índices, cachés del store) se borra con sus pruebas; los grupos de la CLI y las rutas HTTP que vivían solo sobre el store se quitan o se recablean según la lista de abajo; check_rings queda sin el módulo legacy y pending-crossings solo con la entrada de kimun.kernel.base.canon.
- SPARQL por un motor existente sobre la proyeccion a Turtle [draft] - (sparql "<consulta>") responde SELECT, ASK, CONSTRUCT y DESCRIBE con pyoxigraph sobre la proyección TriG de la sesión, como operación del SDK y por las caras existentes, y la respuesta dice hasta dónde miró: momento de la proyección, contextos incluidos, tripletas y motor.
- Manifiesto pkg.edn, resolver topologico por anillo y verificador pkg check [draft] - Definir el esquema pkg.edn, el resolvedor topologico por anillos (1 -> 2 -> 3 -> 4) con tres origenes explicitos (bundled, kimun/packages/*, kimun.lock.edn), formalizar los 18 vocabularios compilados de resources/kimun/vocab/ como paquetes de Anillo 1, y exponer kimun pkg check integrado con scripts/check_rings.clj.
- Resolucion automatica de namespaces por ambito y unificacion del Anillo 1 [draft] - Unificar la puerta de entrada Clojure (R A B) -> Anillo 0 hoy partida entre lib.declare y lib.session, implementar el resolvedor lexico de namespaces por ambito en 4 pasos (calificado, :vocab activo, unico en scope, ambiguedad local explicita), deduplicar paquetes con mismo :iri y desambiguar @prefix deterministicamente al exportar RDF.
- Templates por anillo, contrato uniforme de proyecciones y kimun pkg new [draft] - Formalizar contratos ejecutables y suites de prueba minimas para los anillos 1-4, unificar el contrato de salida {:data :projection :lost :looked :empty-reason} en todas las proyecciones de Anillo 3, y proveer el generador kimun pkg new --ring <1|2|3|4> <id>.
- Empaquetar SLDB sobre nucleo Kimun por anillos (onto, docs, cli y migrate) [draft] - Empaquetar SLDB como la primera suite real multi-anillo externa sobre el nucleo Kimun: sldb/onto (Anillo 1), sldb/docs (Anillo 3), y sldb/cli + sldb/migrate (Anillo 4 en cuarentena), pasando kimun pkg check, contratos por anillo y evaluacion contra el corpus sintetico de SLDB.
