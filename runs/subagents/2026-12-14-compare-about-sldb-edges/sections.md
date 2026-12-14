# Secciones: `has_section` contra `has-section`

- secciones sldb (docs comunes): 6329
- secciones kimun (docs comunes): 6357
- documentos donde el conteo difiere: 14
- de ellos, el exceso de sldb es exactamente el número de «secciones» de sldb cuyo `line_start` cae dentro del frontmatter YAML: 0/14

Los 14 casos son los `RelationTypeDoc` de `sldb/relation_types/`: el store los registra como tipos de relación y no les indexa secciones; kimun les lee sus dos encabezados (el título y `Description`). No hay ningún caso de frontmatter contado como sección en el índice vigente (la comprobación queda en la tabla).

| ruta | sldb | kimun | pseudo-secciones en frontmatter | explicado |
|---|---|---|---|---|
| sldb/relation_types/applies_to_source.md | 0 | 2 | 0 | NO |
| sldb/relation_types/applies_to_target.md | 0 | 2 | 0 | NO |
| sldb/relation_types/composes.md | 0 | 2 | 0 | NO |
| sldb/relation_types/contains.md | 0 | 2 | 0 | NO |
| sldb/relation_types/extends.md | 0 | 2 | 0 | NO |
| sldb/relation_types/has_document.md | 0 | 2 | 0 | NO |
| sldb/relation_types/has_field.md | 0 | 2 | 0 | NO |
| sldb/relation_types/has_model.md | 0 | 2 | 0 | NO |
| sldb/relation_types/has_section.md | 0 | 2 | 0 | NO |
| sldb/relation_types/names.md | 0 | 2 | 0 | NO |
| sldb/relation_types/references.md | 0 | 2 | 0 | NO |
| sldb/relation_types/semantic_equivalent.md | 0 | 2 | 0 | NO |
| sldb/relation_types/semantic_parent.md | 0 | 2 | 0 | NO |
| sldb/relation_types/tagged_as.md | 0 | 2 | 0 | NO |
