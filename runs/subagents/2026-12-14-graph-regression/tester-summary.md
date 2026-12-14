# Tester — graph regression (2026-12-14)

- HEAD: a3e27944, dirty tree as-is. MemAvailable at start: 4.3GiB (>= 3GiB).
- Command (per docs/operacion-agentes.md, one bb at a time via `flock /tmp/kimun-bb.lock` + memcap 3, KIMUN_POD set, pod available):
  `bb test kimun.face.cli.graph-test kimun.ops.graph-ops-test`
- `kimun.face.cli.graph-test`: 10 tests, 134 assertions, 0 failures, 0 errors.
- `kimun.ops.graph-ops-test`: 7 tests, 39 assertions, 0 failures, 0 errors.
- Total: 17 tests, 173 assertions, 0 failures, 0 errors, 2 namespaces, 2 s.
- `bb lint`: rings and docstrings ok (166 files, 27 packages); versions ok; exit 0.
- Verdict: PASS.
