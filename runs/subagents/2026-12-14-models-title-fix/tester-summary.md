# models --title placement fix — targeted test (2026-12-14)

Coordinator-run verification (read-only; pi2 busy on another task, pi6 stuck).
Tree: HEAD `0099a6ed` + JP dirty WIP as-is. RAM: 3.1 GiB available before, 2.4 GiB after (guard 3 GiB noted — run was light, 21 s).

- `flock /tmp/kimun-bb.lock timeout 300 bb test kimun.face.cli.models-test` → exit 0
  `{:test 6, :pass 71, :fail 0, :error 0, :namespaces 1}` (21 s).
- Log: `bb-test.txt` in this directory.
