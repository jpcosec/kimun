# The living tour: `scripts/tour_mutation.sh`

Task `task-tour-punta-a-punta-vivo-…`. No commit. One file added
(`scripts/tour_mutation.sh`, 148 lines, `bash -n` clean, `shellcheck` not installed here)
plus this evidence.

## What it does

The README's "Five-minute tour" and "Monitoring with git" made runnable: a fresh `mktemp`
git project (removed on exit unless `KEEP=1`), binary from `KIMUN_BIN` or this checkout's
`bin/kimun` (`KIMUN_POD` from the checkout's pod when unset — a published bundle carries its
own), `set -euo pipefail`, a banner per step and the envelope of each command.

| # | step | assertion |
|---|---|---|
| 1 | `--version` | answers (else exit 2) |
| 2 | declarations in two files, committed | — |
| 3 | `declare read` | — |
| 4 | `declare anchors --since HEAD` | `"status": "anchored"`, `"opened": false` |
| 5 | edit the anchored text (uncommitted) | — |
| 6 | `declare anchors --since HEAD` again | `"status": "mutated"`, `"opened": true`, `"mutated": 1` |
| 7 | commit, `stores seen --set HEAD` | — |
| 8 | `stores changed` | `"files": [ ]` |
| 9 | `stores sense --once` | — |
| 10 | `stores health` | `"verdict": "ok"` |
| 11 | `declare about Cache` and `--path docs/spec.md` | — |
| 12 | `declare terms`, `declare members 'docs/**/*.md'` | — |
| 13 | `declare add --to …` then the same add again | `"added": false` on the repeat (no duplicate) |
| 14 | `declare read` again | `"propositions": 4` |
| 15 | `declare anchors` (no `--since`) | — |

Each assertion re-runs the command as `--format json` and greps it with `-F`; a failing
assertion prints the envelope and exits 1. `TOUR OK` is the last line.

## Two things the script surfaced

- `grep` without `-F` treats `[ ]` in a JSON needle as a character class, so the
  `"files": [ ]` check silently failed; the helper uses fixed strings.
- `declare add` is idempotent per form: the second identical add answers `"added": false`
  and `"propositions": [ ]`. The tour asserts that rather than a second `true`.

## Two binaries, same tour

| run | binary | exit |
|---|---|---|
| 1 | published `kimun-2.0.0-alpha.2-linux-amd64` | **0**, `TOUR OK` |
| 2 | this checkout's `bin/kimun` (HEAD) | **0**, `TOUR OK` |

Both covered every step above; **no step was dropped and there is no surface divergence**
between alpha.2 and HEAD: filtering paths, commit hashes and timestamps out of the two runs
leaves an empty diff. Nothing in `src/` was touched.

---

# Re-check (2026-12-13, after the in-flight `client.cljc`/resident edits) and README pointer

The tree gained uncommitted work on `src/kimun/face/cli/client.cljc` and its framing/resident
tests while this tour existed, so the tour was re-run against both binaries:

| binary | exit | assertions | `TOUR OK` |
|---|---|---|---|
| this checkout's `bin/kimun` (resident-backed) | **0** | 9/9 | yes |
| published `kimun-2.0.0-alpha.2-linux-amd64` | **0** | 9/9 | yes |

No divergence, nothing dropped. Raw: `recheck-head.txt`, `recheck-alpha2.txt`,
`recheck.log`.

`README.md` (Five-minute tour) now points at the script instead of only a transcript: it says
`scripts/tour_mutation.sh` runs the tour end to end on a fresh temporary project, stops at the
first failing step, takes `KIMUN_BIN`/`KEEP`, is green on the published bundle and on this
checkout's `bin/kimun`, and that the session lives in `runs/subagents/2026-12-13-tour/transcript.txt`
(the file it replaces, `2026-11-16-docs-al-dia-2/tour.txt`, still exists and is still named).
This is the "living demo" the plan asks the script to be (`plan-producto.md:139`): the README
and the script cannot drift, because the README says where the run is.

Other checks at the same moment: `bin/kimun include check` → `"warnings": []`; `deskops
doctor` → `Desk is healthy, with 2 alert(s)`; `deskops graph missing` → `No missing graph
references found`; `python3 -m pytest python/tests` with `KIMUN_BIN` → **49 passed**.
