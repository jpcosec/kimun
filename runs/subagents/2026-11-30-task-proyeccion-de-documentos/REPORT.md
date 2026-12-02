# Wave 3 Evidence Report — Document Projection as Class + SHACL Shape

- **Task:** `task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl`
- **Design reference:** `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md` §5.8
- **Project ontology:** `kimun/desk.clj`

## Summary of Implementation

1. **Declaration & Kernel Graph (`def-projection`):**
   - `kimun.kernel.graph.db`: Added `:projections {}`, `check-projection-spec`, `:def-projection` op, and `(projections db)`.
   - `kimun.lib.declare.{gate,resolve,declare}` & `kimun.lib.session.session`: Added `(def-projection Name doc? spec)` and `(projections)` DSL bindings, resolved shape predicates/datatypes (`xsd/<T>` -> XML Schema IRI), and validated bidirectional parity on session load (`projection/validate-projections!`).
   - `kimun.lib.rdf.turtle`: Documented projections in `unruled`.

2. **Projection Engine (`kimun.lib.models.projection`):**
   - Derives typed fields from `sh:NodeShape` (`sh:minCount`, `sh:maxCount`, `sh:datatype`, `sh:in`, `sh:class`, `sh:nodeKind`, `sh:pattern`).
   - Enforces bidirectional field parity (`:projection/field-mismatch`).
   - Ingests documents bound via `(isa (files "...") Class)` in two passes as `:observed` propositions (`:by "projection <Name>"`), resolving `id` references (`sh:class`) to `(at path)` anchors and SKOS labels via `skos/prefLabel`, and recording parse/template failures as `:projection/unreadable` without aborting the session.
   - Deterministically compiles Clojure field maps back to UTF-8 Markdown (`render`) and reports round-trip diff classifications (`compare-roundtrip`).

3. **Session & SDK Wiring (`kimun.ops.plugins`, `kimun.ops.sdk`):**
   - Auto-ingests linked projection files in `open-project-session` and `reload-fn` (`{:roundtrip? false}` during open so round-trip diffing runs lazily in `projection-report`).
   - Added `(projection-rules name)`, `(projection-report)` / `(projection-report name)`, and `(write-projection! path fields opts)` (validation, disk field merge, deterministic render, `:before-write` guard, optimistic `:expected-hash` / `:base` 3-way merge, `--read-only` check, and live session reload).

4. **Desk Ontology & Projections (`kimun/desk.clj`):**
   - Declares `desk/Task` with 7 `rdfs:subClassOf` subtypes (`TaskCode`, `TaskRefactor`, `TaskDesign`, `TaskAudit`, `TaskMigration`, `TaskDocs`, `TaskResearch`), `desk/Review`, `desk/TaskStatus` (`skos:ConceptScheme`) with 4 SKOS status concepts (`draft`, `active`, `ready_for_testing`, `closed`), `desk/TaskShape` (24 fields), `desk/ReviewShape` (21 fields), `TaskDoc`, `ReviewDoc`, and `(isa (files ...) ...)` bindings.
   - Reuses standard vocabulary properties: `dcterms/identifier`, `dcterms/title`, `dcterms/abstract`, `dcterms/requires`, `dcterms/created`, `dcterms/subject`, and `prov/wasAttributedTo`.

## Real Repository Findings (`./bin/kimun --memory "(dissoc (projection-report) :roundtrips)"`)

- **Linked documents matched & read:** **281 / 281** (0 `:projection/unreadable`)
  - `ReviewDoc` (`desk/reviews/**/*.md`): **271** matched, **271** read, **0** unreadable
  - `TaskDoc` (`desk/tasks/task-*.md`): **10** matched, **10** read, **0** unreadable
- **SHACL validation (`conforms: false`, 3 genuine violations):**
  - All 3 `sh:ClassConstraintComponent` violations are on `vocab.dcterms/requires` (`depends_on`) referencing `"task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida"`, an archived/absent task ID not present among the 10 active `desk/tasks/task-*.md` files.
  - Zero violations across all 271 `ReviewDoc` receipts.
- **Round-trip summary (`losses.edn`):**
  - `total`: 281, `exact`: 0, `with-losses`: 281
  - `sldb-frontmatter-block`: 258 (files carrying unmodeled `sldb:` provenance YAML keys)
  - `frontmatter-comments`: 271 (all `ReviewDoc` files carrying template YAML `# ...` comments)
  - `yaml-or-section-normalization`: 281 (YAML formatting / quote / list style normalization)

## Artifacts

- `runs/subagents/2026-11-30-task-proyeccion-de-documentos/projection-report.edn`
- `runs/subagents/2026-11-30-task-proyeccion-de-documentos/losses.edn`
- `runs/subagents/2026-11-30-task-proyeccion-de-documentos/projection-rules.edn`
- `runs/subagents/2026-11-30-task-proyeccion-de-documentos/validation.txt`
