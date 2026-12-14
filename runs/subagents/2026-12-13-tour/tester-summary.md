# Tester validation — tour_mutation.sh (2026-12-13)

Independent run. No edits outside this file. MemAvailable 5.0–5.4 GiB.
Binary: `/tmp/kimun-a2/kimun-2.0.0-alpha.2-linux-amd64/bin/kimun` (published bundle).

## Verdict: PASS — 4/4

### 1. Static — PASS

- `bash -n scripts/tour_mutation.sh` → exit 0 (146 lines).
- `set -euo pipefail` on line 15; `BIN="${KIMUN_BIN:-$REPO_ROOT/bin/kimun}"` (line 20, with an
  executable check → clear `tour:` error); `KEEP=1` keeps the temp project and prints its path
  (trap on EXIT, line 57); `KIMUN_POD` auto-set from the repo pod if present.

### 2. First run — PASS: `exit=0`, 139 lines, ends `TOUR OK`.

### 3. Transcript content — PASS (3 key lines)

- Anchored: `:status :anchored, :opened false` → `summary: {:files 2, :anchors 1, :opened 0, :by-status {:anchored 1}}`
- Mutated after the edit: `:status :mutated, :opened true, :lines [2 5]` → `summary: {:files 2, :anchors 1, :opened 1, :by-status {:mutated 1}}`
- Health: `stores health` → `status: ok` / `verdict: ok`; sense prints `certainty: {"cache-decision" :firm}` and `changed: {:since …, :dirty false, :files []}`.
- `declare about Cache` → `results: [… :via :term …]`, `summary: {:results 1}`; `--path docs/spec.md`
  → 2 results (`:via :files`, `:via :anchor`).
- `declare add` → `added: true` with `:by "kimun tour"`, then `declare read` → `summary: {:files 2,
  :relations 3, :propositions 4}` (the new proposition is in the project). The later
  `[ok] … -> "added" : false` is the script's idempotent re-add assertion, as its comment states.

### 4. Second run (same binary, fresh temp dir) — PASS: `exit=0`, `TOUR OK`; diff vs first run is
only the two git commit hashes (`head`/`since`), which vary by commit timestamp.

## Notes

- Nothing built, nothing written outside `mktemp -d`; temp project removed on exit (`KEEP` unset).
