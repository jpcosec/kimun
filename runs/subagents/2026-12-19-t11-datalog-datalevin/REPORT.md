# Report: T11 — Freeze minimal in-memory Datalog subset and Datalevin differential equivalence

- **Date:** 2026-12-19
- **Changes:**
  - `components/query/src/kimun/query/{datalog,interface/datalog}.cljc`: added `supported-in-memory-subset` freezing the minimal subset used by `support`, `action`, and `session` (`D7`).
  - `components/pkg/src/kimun/pkg/{contracts,interface/contracts}.cljc`: added `make-datalevin-engine` (`DerivedEngine` backed by `kimun.ports.interface.datalevin` `1.2.11` LMDB with full `reset!` wipe + `sync!` rebuild).
  - `components/query/test/kimun/query/datalog_datalevin_equiv_test.cljc`: live differential equivalence across 5 canonical query forms (`:prop/r`, `:entity/id`, `:prop/context`, `:prop/how`, `:prop/by`) + `verify-ring2-engine` wipe/rebuild proof.
- **Validation (`validation.txt`):**
  - `bb lint`: 321 files, 27 packages ok
  - `bb arch`: 321 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 4 namespaces, 25 tests, 154 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
