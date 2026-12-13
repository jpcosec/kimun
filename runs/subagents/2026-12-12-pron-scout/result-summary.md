# Scout pron plugin (2026-12-12, read-only, pi2)

Pron (`/home/jp/proyectos/SLDB_1/pron`) is a SHRDLU over sldb documents:
`RelationTypeDoc`/`RelationDoc` models as transitive verbs, writes as action
verbs; sentences → addresses/edges/writes, dialogue session, move log
(`README.md:8-11`).

## Why no `kimun-plugin-pron` was scaffolded

1. **Pron is archived**: `README.md:3-6` — «Repositorio archivado (2026-11-25).
   JP decidió archivar pron: no recibe trabajo nuevo.» Creating a new plugin
   consumer for it contradicts that owner decision.
2. **Its surviving capacities were assigned to sldb, not kimun**
   (`README.md:5-6`): valid-relation rejection before write, whole-move
   prevalidation, persistent cross-session move log with undo. The owner
   correction of 2026-12-12 («outside the sldb repo») concerned the Python
   wrapper/consumers generally; it does not reassign these three to kimun.
3. The rest (forms, lexicon, dialogue, planner — SHRDLU surfaces in
   `session.py`/sexpr/plnr) has no kimun counterpart and per the archive note
   is kept only as reference, not ported.

## What already covers pron's store-reading needs in kimun

- `kimun stores ingest --from-v1` reads pron's `.sldb` payloads read-only
  (fixture `test/fixtures/v1-store/`).
- `kimun declare read` + propositions shape (`src/kimun/lib/declare/propositions.cljc`),
  `kimun sparql` for predicate queries.
- Python wrapper `python/kimun` (ingest/models/declare/serve) if a Python
  consumer ever needs it.

## If ever unblocked

Bounded slice would be `kimun-plugins/kimun-plugin-pron/packages/pron/{onto,readers,cli}`
following `kimun-plugin-deskops` pkg.edn shapes, validated fixture-based via
kimun's `test/fixtures/plugins/` — requires a pron-shaped fixture store first.
Not done: inventing pron data inside kimun-land without an owner un-archive.
