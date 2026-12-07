# E1: kimun lee el desk de deskops igual que sldb (2026-12-07)

Prueba de E1 (`SLDB_1/sala/2026-12-02-migracion-kimun/estrategia.md`): sobre un store real, el desk de
`SLDB_1/deskops`, la lectura de kimun coincide con la de sldb y cada diferencia está vacía o explicada.

## Cómo se corrió

- `python3 scripts/deskops_compare.py` (rama `e1-sombra-deskops`), sin argumentos: escribe en esta carpeta.
- Copia: `git clone` del HEAD de `/home/jp/proyectos/SLDB_1/deskops` (`eaaa68103b39d2df06dc19e11b5d3169d508b7c8`)
  en un `mkdtemp` bajo `/dev/shm`, borrado al terminar. En la copia, sldb corre `stores build` y `edges rebuild`
  (con `PYTHONPATH` en la copia) y kimun corre `declare read --format json` con los lectores de
  `scripts/deskops_readers/` en `kimun/`.
- Del desk real no se escribió nada: `git -C …/deskops status --short` dio 44 líneas antes y después (cambios de
  otra sesión, sin commitear, que el clon no lleva).
- `stores build` cambió en la copia `.sldb/core/models/InboxNoteDoc.yaml` (`documents_count` 173 → 179, y sus
  hashes) y `.sldb/core/store_index.yaml`: el `.sldb/core` commiteado en `eaaa6810` está atrasado respecto de
  sus documentos. Se compara contra el store reconstruido.
- kimun: 17 archivos de declaraciones, 75 relaciones, 21 lecturas, 22 397 proposiciones leídas, 0 `reading-errors`.
  sldb: 2391 documentos en el catálogo (2367 en el índice de aristas), 0 `problems`, 0 `stale`, 947 referencias sin resolver.

Archivos: `result.json` (tablas y cada diferencia con su categoría y explicación), `sldb-graph.json.gz` (lo que
sldb indexa: documentos con su payload, aristas entre documentos, tags, secciones, tipos de relación, referencias
sin resolver, aristas de modelo), `kimun-propositions.json.gz` (las proposiciones leídas),
`baseline-lectores-2026-11-16-result.json.gz` (la misma comparación con los 13 lectores de
`runs/subagents/2026-11-16-lectores-desk/readers`, antes de los arreglos).

## Qué se compara

1. **Documentos por clase.** Cada documento del catálogo de sldb (`select_documents`) contra el `isa` de kimun
   leído del mismo archivo: clase esperada (tabla `CLASS_MAP` del script), identidad (nombre, `id` o `name` del
   payload) y, para la familia de tareas, el modelo que da `task_type`.
2. **Campos que son relaciones.** Cada campo de `__references__`, `__containment__` o que aparece en una arista o
   en `edges unresolved`, valor por valor, contra la relación que emite el lector (`FIELD_RELATIONS`).
3. **Aristas del índice.** Cada arista documento→documento (`references`, `contains`, `composes`, las de un
   RelationDoc), `tagged_as` y `has_section` de cada documento, y los nodos `relation_type`.

Categorías: reader gap, sldb artifact, out of profile, real kimun bug, unexplained. Una diferencia que ninguna
regla explica queda `unexplained`.

## Documentos por clase

| Clase sldb | Clase kimun | sldb | kimun | coinciden | diferencias (categoría) |
|---|---|---:|---:|---:|---|
| AtomAdrDoc | AtomAdr | 6 | 6 | 6 | 0 |
| AtomDoc | Atom | 243 | 243 | 243 | 0 |
| BoardDoc | Board | 1 | 1 | 1 | 0 |
| CrossroadDoc | Crossroad | 1 | 1 | 1 | 0 |
| InboxNoteDoc | InboxNote | 179 | 179 | 179 | 0 |
| MaterializationContractDoc | Materialization | 389 | 390 | 389 | 1 sldb artifact |
| PillDoc | Pill | 29 | 29 | 29 | 0 |
| RelationDoc | LifecycleRelation | 5 | 5 | 5 | 0 |
| RelationTypeDoc | RelationType | 19 | 19 | 19 | 0 |
| RepositoryDoc | Repository | 7 | 7 | 7 | 0 |
| ReviewDoc | Review | 1156 | 1156 | 1156 | 0 |
| RitualDoc | Ritual | 7 | 7 | 7 | 0 |
| RoleDoc | Role | 4 | 4 | 4 | 0 |
| RuleDoc | LifecycleRule | 16 | 18 | 16 | 2 sldb artifact |
| RunDoc | Run | 263 | 264 | 263 | 1 sldb artifact |
| RuntimeProfileDoc | Runtime | 4 | 4 | 4 | 0 |
| TaskAggregateDoc | Task | 4 | 4 | 4 | 0 |
| TaskCodeDoc | Task | 32 | 32 | 32 | 0 |
| TaskDebugDoc | Task | 1 | 1 | 1 | 0 |
| TaskDocsDoc | Task | 3 | 3 | 3 | 0 |
| TaskExternalDoc | Task | 5 | 5 | 5 | 0 |
| TaskRefactorDoc | Task | 15 | 15 | 15 | 0 |
| ViewDoc | View | 2 | 2 | 2 | 0 |

## Aristas del índice de sldb

| Arista sldb | Clase origen | Campo | Relación kimun | sldb | kimun | coinciden | diferencias |
|---|---|---|---|---:|---:|---:|---:|
| composes | BoardDoc | task_summaries | has-tasks | 60 | 60 | 60 | 0 |
| contains | BoardDoc | pills | has-pills | 7 | 7 | 7 | 0 |
| contains | BoardDoc | rituals | has-rituals | 5 | 5 | 5 | 0 |
| contains | BoardDoc | tasks | has-tasks | 60 | 60 | 60 | 0 |
| has_section | 21 clases |  | has-section | 6226 | 6226 | 6226 | 0 |
| references | AtomAdrDoc | partial_supersedes | adr-partially-supersedes | 1 | 1 | 1 | 0 |
| references | ReviewDoc | subject | has-subject | 58 | 1005 | 58 | 947 |
| references | RunDoc | role_id | run-by-role | 0 | 263 | 0 | 263 |
| references | RunDoc | task_id | run-of-task | 0 | 263 | 0 | 263 |
| references | 6 clases | atoms | uses | 5 | 5 | 5 | 0 |
| references | 6 clases | current_node | at-node | 60 | 60 | 60 | 0 |
| references | 6 clases | depends_on | depends-on | 102 | 102 | 102 | 0 |
| references | 6 clases | references | cites | 9 | 65 | 9 | 56 |
| relation_type node | RelationTypeDoc |  | isa RelationType | 19 | 19 | 19 | 0 |
| supersedes | AtomAdrDoc |  | supersedes | 1 | 1 | 1 | 0 |
| tagged_as (derived) | 21 clases |  |  | 9530 | 0 | 0 | 9530 |
| tagged_as | 21 clases | tags | tagged | 2129 | 2133 | 2129 | 4 |
| task_activates | RitualDoc |  | task-activates | 1 | 1 | 1 | 0 |
| task_completes | RitualDoc |  | task-completes | 1 | 1 | 1 | 0 |
| task_hands_to_closeout | RitualDoc |  | task-hands-to-closeout | 1 | 1 | 1 | 0 |
| task_returns_to_execution | RitualDoc |  | task-returns-to-execution | 1 | 1 | 1 | 0 |

Desglose de las diferencias (todas explicadas):
- `references` `subject` de ReviewDoc, 947: `edge_target_unresolved` (sldb artifact). El campo nombra una tarea
  que ya no está en el store; sldb no indexa la arista y la lista en `edges unresolved`; kimun guarda la
  proposición tal como está escrita. El valor del campo coincide en los 1005 casos (tabla de campos).
- `references` `task_id`/`role_id` de RunDoc, 526: 498 `edge_target_not_a_document` (el id no es de un documento
  del store) y 28 `edge_bare_id_not_indexed`: RunDoc declara esos campos en `__references__` sin
  `__reference_models__`, y sldb (`store/edge_index/declared_references.py`, `_field_edges`) solo indexa
  `Model:id`, rutas o campos con modelos permitidos; con un id pelado no indexa nada ni lo reporta. kimun apunta
  al mismo documento. Ambas son sldb artifact.
- `references` `references` de tareas, 56: `edge_target_not_a_document` (rutas a planes, URLs, archivos que no son
  documentos del store).
- `tagged_as` `tags`, 4: `tag_dropped_by_model_validator` (out of profile). Cuatro reviews de
  `task-un-solo-vocabulario-de-tags-…` llevan `workspace:desk` en el archivo; el validador pydantic de deskops
  (`tag_vocabulary.canonical_tags`) lo quita antes de que sldb lo indexe. kimun lee el archivo como está.
- `tagged_as (derived)`, 9530 aristas (21 entradas, una por clase): `tag_from_model_semantics` (out of profile).
  Son los `__semantics__` del modelo y sus tags de representación (`representation.markdown`,
  `source.document.markdown`), que sldb copia en cada documento. En kimun eso es un hecho de la clase, que sale
  del compilador de E2, no de leer el documento. Ninguno quedó sin explicar (`tag_derived_unexplained`: 0).

## Campos que son relaciones (valores del payload)

| Campo | Relación kimun | Clases | valores sldb | valores kimun | coinciden | diferencias |
|---|---|---|---:|---:|---:|---:|
| partial_supersedes | adr-partially-supersedes | AtomAdrDoc | 1 | 1 | 1 | 0 |
| supersedes | adr-supersedes | AtomAdrDoc | 0 | 0 | 0 | 0 |
| pills | has-pills | BoardDoc | 7 | 7 | 7 | 0 |
| rituals | has-rituals | BoardDoc | 5 | 5 | 5 | 0 |
| tasks | has-tasks | BoardDoc | 60 | 60 | 60 | 0 |
| source_id | relation-source | RelationDoc | 5 | 5 | 5 | 0 |
| target_id | relation-target | RelationDoc | 5 | 5 | 5 | 0 |
| subject | has-subject | ReviewDoc | 1005 | 1005 | 1005 | 0 |
| role_id | run-by-role | RunDoc | 263 | 263 | 263 | 0 |
| task_id | run-of-task | RunDoc | 263 | 263 | 263 | 0 |
| atoms | uses | 6 clases | 5 | 5 | 5 | 0 |
| current_node | at-node | 6 clases | 60 | 60 | 60 | 0 |
| depends_on | depends-on | 6 clases | 102 | 102 | 102 | 0 |
| inherits_from | inherits-from | 6 clases | 0 | 0 | 0 | 0 |
| pills | has-pill | 6 clases | 0 | 0 | 0 | 0 |
| references | cites | 6 clases | 65 | 65 | 65 | 0 |
| notation | has-notation | ViewDoc | 0 | 0 | 0 | 0 |

## Clases y aristas que kimun no lee por diseño (out of profile)

Aristas de modelo, campo, tag o store, que producen los compiladores de E2 (pydantic → Anillo 1,
`store.yaml` → paquete) y no la lectura de documentos: `has_field` 410, `has_model` 28, `extends` 9,
`applies_to_source` 5, `applies_to_target` 5, `semantic_parent` 37, `links_to` 3, `tagged_as` de modelo 97.
`tagged_as` de sección, 30 362: sldb copia los tags del documento en cada sección. `has_document` (2367) es la
pertenencia a la clase y está comparada documento por documento en la primera tabla.

## Documentos que kimun lee y sldb no lleva (sldb artifact, 4)

`desk/lifecycle/rule-adr-owner-receipt.md`, `desk/lifecycle/rule-adr-supersedes.md`,
`desk/materializations/materialization-skill-drift-guard-tests.md`, `runs/subagents/test-deskops-t-1551a4c10d58/run.md`.
`store.yaml` lista esos modelos archivo por archivo y estos cuatro no están en la lista; kimun los lee por glob.

## Totales

Diferencias: 1533 sldb artifact, 25 out of profile, 0 reader gap, 0 real kimun bug, 0 unexplained.
La comparación de TaskDoc del 2026-11-25 (ahora parte del mismo script): 60/60 coinciden, 0 discrepancias.

## Lo que la comparación expuso y se arregló

Con los 13 lectores de 2026-11-16 (`baseline-…`) quedaban 3967 diferencias sin explicar, todas huecos de los
lectores; con los lectores de `scripts/deskops_readers/` quedan 0:

- RunDoc (263) y ViewDoc (2) no tenían lector: `runs.clj`, `views.clj`.
- RelationTypeDoc: `lifecycle.clj` leía `type-*.md` como regla y no leía `sldb/relation_types/` (15 faltantes,
  4 mal clasificados); ahora distingue RelationDoc, RelationTypeDoc y RuleDoc, y lee `desk/supersessions/` y
  `sldb/relation_types/`.
- Las aristas de un RelationDoc (`task_activates`, `task_completes`, `task_hands_to_closeout`,
  `task_returns_to_execution`, `supersedes`) no existían como `(R A B)`; ahora sí.
- AtomAdrDoc y CrossroadDoc salían como `Atom`; ahora la clase sale de `atom_type` y del nombre, y se leen
  `supersedes`/`partial_supersedes`.
- Board: faltaban `pills`, `rituals` y `tags`. Tareas: faltaban `references` (`cites`, como texto) e `inherits_from`.
- Reviews: `has-subject` mezclaba `subject` con `subject_ref` (151 valores que no son documentos); ahora
  `subject_ref` va en `has-subject-ref`.
- Secciones: ningún lector las emitía; `sections.clj` emite `has-section` con la ruta de títulos. Coinciden las 6226.
- Se quitó la lectura de respaldo del frontmatter en `reviews.clj`: kimun ya lee el frontmatter con líneas en
  blanco dentro de un escalar (`profile/frontmatter-end`); sin el respaldo se leen las mismas 1156 reviews y
  7420 proposiciones (corrida en la copia, mismo HEAD).

No apareció ningún bug de kimun (`src/` no se tocó). Tests: `test/kimun/deskops_readers_test.cljc` (1 test,
34 aserciones) corre los lectores sobre un desk de prueba con un caso de cada hueco; `tests/test_deskops_compare.py`
(21 tests) cubre las reglas de clasificación.

## Preguntas para JP

1. sldb lista 947 referencias sin resolver (`edges unresolved`); kimun guarda la proposición y no avisa. ¿kimun debe
   reportar como hallazgo una referencia cuyo destino no tiene clase (en `doctor`, por ejemplo), o basta con la
   proposición?
2. Un validador pydantic `before` que normaliza (`canonical_tags` quita `workspace:desk`): al compilarlo como
   dialecto en E2, ¿es un hallazgo sobre el archivo (dice algo que el modelo no acepta) o una normalización que se
   aplica al leer?
3. Un lector no puede emitir una relación cuyo nombre es un dato: la arista de un RelationDoc necesita un `case`
   con una relación declarada por cada RelationTypeDoc. ¿Se agrega a las lecturas una forma que emita `(R A B)` con
   `R` tomado del documento, o los RelationDoc quedan para el compilador de E2?
4. Un contexto de declaraciones solo importa relaciones de otro, no funciones; los helpers están copiados en cada
   uno de los 17 archivos de `scripts/deskops_readers/`. ¿Se permite `:refer` de funciones entre archivos de `kimun/`?
5. Los cuatro archivos que kimun lee por glob y sldb no lleva: ¿kimun debe seguir el glob (como ahora) o las listas
   de `store.yaml`? (Es además una nota para el desk de deskops: o se trackean o sobran.)
