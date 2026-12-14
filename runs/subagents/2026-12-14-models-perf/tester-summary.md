# models list --counts perf (ddfbaa80) — targeted test (2026-12-14)

Coordinator-run verification (workers pi2/pi3/pi6 panes gone/reaped; read-only test run, no edits).
Tree: HEAD `ddfbaa80` + JP dirty WIP as-is. RAM 4.0 GiB available before, 3.1 GiB after (guard 3 GiB).

- `flock /tmp/kimun-bb.lock timeout 300 bb test kimun.face.cli.models-test` → exit 0
  `{:test 6, :pass 75, :fail 0, :error 0, :namespaces 1}` (27 s).
- Commit under test: `perf(models): list reads the documents only with --counts (16 s -> 7 s here)`.
