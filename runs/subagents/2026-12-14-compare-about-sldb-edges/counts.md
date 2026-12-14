# Conteos de los dos lados

- kimun `declare read` sobre el desk: `{'files': 2, 'relations': 195, 'propositions': 1748, 'readings': 21, 'read-propositions': 25143, 'reading-errors': 0}`
- sldb: 2417 documentos y 52634 aristas de documento, 564 de modelo, 68 del store
- documentos comunes: 2417

| hecho | sldb | kimun (docs comunes) | correspondencia |
|---|---|---|---|
| clase del documento | 2393 `has_document` | 2417 con `type`/`isa` | type/isa (sldb: model -> document; kimun: document -> class) |
| secciones | 6309 | 6357 | has-section |
| etiquetas | 42557 | 2140 | tagged |
| Board: `contains` | 59 | 59 (`has-tasks` + `has-pills` + `has-rituals`) | has-tasks + has-pills + has-rituals (Board) |
| Board: `composes` | 47 | 47 (`has-tasks`) | has-tasks (Board) |
| aristas escritas (RelationDoc) | 5 | 5 `relation-source/target/type` | relation-docs.md |
| referencias de campo | 1236 `references` | una relación por campo | split by field: has-subject, has-fact, cites, has-subject-ref, ... |
| tipos de relación | 14 fuente + 14 destino | 14 + 14 | relation-types.md |
| esquema de modelos | 411 `has_field` + 32 `extends` | no es lectura por documento | class fields (shape / projection), not a per-document reading |
| registro del store | 28 `has_model` + 37 `semantic_parent` | no lo lee | nothing per document (store -> model registry) |
