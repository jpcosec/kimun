# T3a — Ring 0 service protocols, conformance suites, and `projects/core` closure

## What changed
- `components/ports/src/kimun/ports/contracts.cljc` & `components/ports/src/kimun/ports/interface/contracts.cljc`:
  - Added pure Ring 0 `defprotocol`s: `ParserPort`, `WorkspaceIO`, `LanguageReader`, `CapabilityProvider` and their delegating public interface.
- `components/ports/src/kimun/ports/treesitter.cljc` & `interface/treesitter.cljc`:
  - Added `make-parser` implementing `kimun.ports.contracts/ParserPort`.
- `components/pkg/src/kimun/pkg/contracts.cljc` & `interface/contracts.cljc`:
  - Added reusable conformance suites: `check-parser-port-contract`, `check-workspace-io-contract`, `check-language-reader-contract`, `check-capability-provider-contract`.
- `components/pkg/test/kimun/pkg/contracts_protocols_test.cljc`:
  - Tests all 4 conformance suites, including real `treesitter/make-parser` and an explicit unavailable `ParserPort` stub.
- `projects/core/deps.edn`:
  - Declares the strict core closure (`anchoring`, `base`, `graph`, `ports`, `trees`) with zero leaks (verified by `poly check`).

## Validation (`validation.txt`)
- `poly check`: exit 0 (`projects/core` and `projects/kimun`)
- `bb lint`: exit 0 (`rings and docstrings ok: 302 files, 27 packages`; `versions ok`)
- `bb arch`: exit 0 (`arch ok: 302 files, 0 module.other, 0 cycles, 0 cross-ring violations`)
- `bb test kimun.pkg.contracts-protocols-test kimun.ports.treesitter-test kimun.lint-test kimun.architecture-self-index-test`: exit 0 (`{:test 23, :pass 185, :fail 0, :error 0, :namespaces 4}`)
- `bb oracle`: exit 0 (`14 rows, 0 mismatches`)
- `bin/kimun include check`: exit 0
