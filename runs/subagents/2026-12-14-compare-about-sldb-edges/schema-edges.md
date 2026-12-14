# Aristas de esquema (no son lectura por documento)

`origin: schema` las deriva el modelo: son metadatos del modelo o del store, no contenido del desk.

## Documento (records edges)

- por relación: {'references': 1236, 'contains': 59, 'composes': 47, 'applies_to_source': 14, 'applies_to_target': 14}
- por modelo: [('ReviewDoc', 1008), ('BoardDoc', 106), ('TaskCodeDoc', 74), ('TaskAggregateDoc', 54), ('TaskDoc', 44), ('TaskRefactorDoc', 42), ('RelationTypeDoc', 28), ('TaskDocsDoc', 10)]
- kimun: split by field: has-subject, has-fact, cites, has-subject-ref, ...

### `references` por modelo

| modelo sldb | aristas | relaciones kimun del mismo modelo (docs comunes) |
|---|---|---|
| ReviewDoc | 1008 | has-actor 1159, has-engine 1159, has-kind 1159, has-verdict 1159, has-subject 1008, has-fact 483 |
| TaskCodeDoc | 74 | touches 28, depends-on 27, cites 23, at-node 21, has-status 21, has-type 21 |
| TaskAggregateDoc | 54 | depends-on 46, at-node 4, cites 4, has-status 4, has-type 4 |
| TaskDoc | 44 | has-status 27, has-type 26, touches 22, depends-on 9, uses 2, at-node 1 |
| TaskRefactorDoc | 42 | touches 29, depends-on 19, cites 12, at-node 11, has-status 11, has-type 11 |
| TaskDocsDoc | 10 | depends-on 4, at-node 3, cites 3, has-status 3, has-type 3 |
| TaskDebugDoc | 2 | at-node 1, cites 1, has-status 1, has-type 1 |
| AtomAdrDoc | 1 | answers 6, adr-partially-supersedes 1 |
| TaskExternalDoc | 1 | at-node 1, has-status 1, has-type 1 |
## Modelo (records edges_model)

- por relación: {'tagged_as': 121, 'has_field': 411, 'extends': 32}
- por modelo: [('TaskRefactorDoc', 33), ('TaskAggregateDoc', 32), ('TaskCodeDoc', 32), ('TaskDebugDoc', 32), ('TaskDecisionDoc', 32), ('TaskDocsDoc', 32), ('TaskExternalDoc', 32), ('TaskDoc', 31)]
- kimun: tagged

## Store (records edges_store)

- por relación: {'has_model': 28, 'links_to': 3, 'semantic_parent': 37}
- por modelo: [(None, 68)]
- kimun: nothing per document (store -> model registry)

