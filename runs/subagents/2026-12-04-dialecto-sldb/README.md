# kimun knows no sldb address grammar (option A, owner 2026-12-03)

- `targeted-25-namespaces-before-symbol-fix.txt`: 151 tests, 1525 assertions, 1 error, in the new
  sldb/addresses SHACL test, which wrote `{:term …}` (not declaration syntax); fixed to `(symbol "…")`.
- `sldb-addresses-test.txt`: sldb.addresses-test after the fix, 3 tests, 12 assertions, 0 failures.
- `sldb-packages-and-graph-ops.txt`: kimun.sldb-packages-test + kimun.ops.graph-ops-test, 18 tests,
  86 assertions, 0 failures.
- `lint.txt`: bb lint. `bin/kimun pkg check` ok (27 packages, sldb/addresses in Ring 1);
  `bin/kimun include check` ok (pre-commit hook too).
