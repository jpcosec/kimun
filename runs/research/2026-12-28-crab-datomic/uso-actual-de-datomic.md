# Cómo usa kimun Datomic Local hoy (2026-12-28)

Lectura estática de `main` (`adfc4e3d`), sin correr JVM ni tests. Cada punto trae su `ruta:línea`.
Reproducir el conteo de lectores del mapa: `rg -c ':propositions' components/*/src bases/*/src`
(47 archivos, 217 apariciones el 2026-12-28).

## Bases y autoridad
- Tres representaciones: el mapa `graph.db`, que valida y leen las sesiones; una base en disco por
  proyecto y rama (`components/database/src/kimun/database/core.cljc:198-219`), escrita por un hilo
  después de responder (`components/graph-store/src/kimun/graph_store/core.cljc:162-171`); y una
  base `:mem` por vista de consulta (`components/graph-query/src/kimun/graph_query/core.cljc:154`).
- `d-q` no lee la base en disco: lee la `:mem`, reconstruida desde el mapa con `db->datoms`
  (`graph_query/core.cljc:158`). `pull` lee el mapa de la vista (`graph_query/core.cljc:227`).
- La base en disco solo se lee entera al abrir (`graph_store/core.cljc:14-19`) y se trata como
  derivada de los archivos: si no abre, se aparta y se reconstruye (`database/core.cljc:164-189`).
- Con RDF en texto por llamada son cuatro formas del grafo y tres motores
  (`components/shacl/src/kimun/shacl/core.cljc:78,94`, `components/sparql/src/kimun/sparql/core.cljc:141`,
  `components/reasoner/src/kimun/reasoner/core.cljc:139`).

## Esquema
- En disco: `database/core.cljc:32-53`. En la vista: `kimun-schema`,
  `components/datom-mapping/src/kimun/datom_mapping/datalog.cljc:14-81`.
- Refs: solo `:prop/a`, `:prop/b` y `:anchoring/prop`. `:prop/r` y `:prop/context` son strings.
- El id de la proposición es `digest {:r :a :b :context}` (`components/graph/src/kimun/graph/db.cljc:145-153`):
  el contexto entra en la identidad y no hay RAB separado del CRAB.
- La vista `:mem` guarda las refs como strings y une por `:kimun.graph-query/eid`
  (`graph_query/core.cljc:21`): sin refs nativas ni navegación inversa.

## Consultable y opaco
- Consultables en disco: r, a, b, contexto, source-file, seq, how, by; por anchoring file, line, how,
  by, reason, replaces (`database/core.cljc:42-48`).
- En `:prop/extra-edn` y `:anchoring/extra-edn`: `:why`, `:fingerprint`, `:source(s)`, `:rev`
  (`graph_store/stored.cljc:38-50,139,191`).
- En `:blob/*` (EDN troceado): relaciones, tipos, vistas, proyecciones, contextos, plugins, comandos,
  hooks, la huella y las actividades (`graph_store/core.cljc:31-46`). Las actividades tienen esquema
  en la vista (`datalog.cljc:78-81`) pero `db->tx-data` no las emite.

## Tiempo
- `as-of` existe como `(db conn t)` (`database/core.cljc:249-251`) y solo lo llaman tests.
  `since`, `history` y `tx-range` no aparecen en `src`.
- La transacción lleva `:pub/head`, `:pub/files-root` y `:pub/rules` (`database/core.cljc:390-393`);
  nadie los lee, y no hay autor, causa ni lote.
- Cada publicación transacciona la diferencia (`graph_store/stored.cljc:200-243`); más de 4000 ítems
  se parten en varias transacciones marcadas `publishing` (`database/core.cljc:397-404`).
- Lo `:observed` de una fuente que cambia se quita del mapa (`graph/db.cljc:700-716`) y se retracta.
  No hay retirado, desconocido ni falso.
- Una proposición quitada deja su entidad con `:prop/id` y sin `:prop/r` (`stored.cljc:214`).

## Especulación y concurrencia
- `with-ops` (`d/with`) está implementado (`database/core.cljc:297-301`) y solo lo usa un test. La
  validación previa corre sobre el mapa (`components/project-writer/src/kimun/project_writer/guarded.cljc:1-3`,
  `components/ontology-bridge/src/kimun/ontology_bridge/what_if.cljc:1-5`).
- `publish!` compara `:basis` con `(:t value)` bajo `locking` de la JVM (`database/core.cljc:383-388`):
  no es `:db/cas`, y una publicación en varias transacciones no es atómica.

## Sentido, verdad y respaldo
- `:how` ∈ `:declared :observed :proposed :calculated` (`graph/db.cljc:62-65`).
- Estados de ancla y certeza se calculan en cada llamada y no se guardan
  (`components/anchoring/src/kimun/anchoring/declared.cljc:209-292`, `components/support/src/kimun/support/support.cljc:1-22`).
- sinnvoll/sinnlos/unsinnig y anclado/derivado solo están en `docs/v2/drafts/capa-g-dudas.md`.
- No hay composiciones (premisas → conclusión), corridas de verificador ni veredictos guardados.

## Reglas
- Las reglas del usuario (`%`) llegan a Datomic (`components/graph-query/src/kimun/graph_query/translate.cljc:265-270`).
  `subclass*` se traduce a funciones Clojure sobre el mapa (`translate.cljc:234`).
- SHACL (pyshacl), SPARQL (pyoxigraph) y OWL RL (owlrl) van al adaptador Python
  (`adapters/semantic/kimun_semantic/ops.py:276,327,372`), con el mapa compilado a Turtle en cada llamada.

## Fuentes
- Un anchoring es archivo + línea. La raíz Merkle es un string en la transacción; el árbol no se
  guarda. No hay entidad fuente, revisión ni ocurrencia por revisión.
