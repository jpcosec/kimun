# Tipos de relación: `applies_to_source/target` contra `has-source-types/target-types`

- tipos en el registro sldb: 16 · leídos por kimun: 16
- solo sldb: []
- solo kimun: []
- con tipos distintos: []

- `applies_to_source`: sldb {'source': {'relation_type'}, 'target': {'sldb_model'}} · kimun {'source': {'relation_type'}, 'target': {'sldb_model'}}
- `applies_to_target`: sldb {'source': {'relation_type'}, 'target': {'sldb_model'}} · kimun {'source': {'relation_type'}, 'target': {'sldb_model'}}
- `extends`: sldb {'source': {'sldb_model'}, 'target': {'sldb_model'}} · kimun {'source': {'sldb_model'}, 'target': {'sldb_model'}}
- `has_document`: sldb {'source': {'sldb_model'}, 'target': set()} · kimun {'source': {'sldb_model'}, 'target': set()}
- `has_field`: sldb {'source': {'sldb_model'}, 'target': {'sldb_field'}} · kimun {'source': {'sldb_model'}, 'target': {'sldb_field'}}
- `has_model`: sldb {'source': {'sldb_store'}, 'target': {'sldb_model'}} · kimun {'source': {'sldb_store'}, 'target': {'sldb_model'}}
- `has_section`: sldb {'source': set(), 'target': {'sldb_section'}} · kimun {'source': set(), 'target': {'sldb_section'}}
- `names`: sldb {'source': {'anchor'}, 'target': set()} · kimun {'source': {'anchor'}, 'target': set()}
- `semantic_equivalent`: sldb {'source': {'semantic_tag'}, 'target': {'semantic_tag'}} · kimun {'source': {'semantic_tag'}, 'target': {'semantic_tag'}}
- `semantic_parent`: sldb {'source': {'semantic_tag'}, 'target': {'semantic_tag'}} · kimun {'source': {'semantic_tag'}, 'target': {'semantic_tag'}}
- `supersedes`: sldb {'source': {'AtomAdrDoc'}, 'target': {'AtomAdrDoc'}} · kimun {'source': {'AtomAdrDoc'}, 'target': {'AtomAdrDoc'}}
- `tagged_as`: sldb {'source': set(), 'target': {'semantic_tag'}} · kimun {'source': set(), 'target': {'semantic_tag'}}
- `task_activates`: sldb {'source': {'RitualDoc'}, 'target': {'RitualDoc'}} · kimun {'source': {'RitualDoc'}, 'target': {'RitualDoc'}}
- `task_completes`: sldb {'source': {'RitualDoc'}, 'target': {'RitualDoc'}} · kimun {'source': {'RitualDoc'}, 'target': {'RitualDoc'}}
- `task_hands_to_closeout`: sldb {'source': {'RitualDoc'}, 'target': {'RitualDoc'}} · kimun {'source': {'RitualDoc'}, 'target': {'RitualDoc'}}
- `task_returns_to_execution`: sldb {'source': {'RitualDoc'}, 'target': {'RitualDoc'}} · kimun {'source': {'RitualDoc'}, 'target': {'RitualDoc'}}
