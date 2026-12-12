# Release v2.0.0-alpha.1 — run 49029692781 diagnosis (cancelled)

- Run: https://github.com/jpcosec/kimun/actions/runs/49029692781
- Id: **49029692781** · event `push` · ref `v2.0.0-alpha.1` · head `db5bef4f04961c133bdbf8810cd8936fb99510e4`
- Created 2026-12-12T21:40:15Z · final status **completed / cancelled** (cancelled by coordinator at 22:27:04Z; it could not succeed)
- Push + tag are done and stay: `main` `2049adcf..db5bef4f`, tag `v2.0.0-alpha.1` → `db5bef4f`. **No GitHub Release was created** (`gh release view v2.0.0-alpha.1` → `release not found`).

## Per-job conclusions (`jobs.txt`)

| job id | job | conclusion |
|---|---|---|
| 150810472392 | pod (windows-amd64, windows-latest, pod-kimun-treesitter.exe, target) | **failure** |
| 150810472623 | pod (macos-amd64, macos-13, pod-kimun-treesitter, target) | **cancelled** (never started) |
| 150810472640 | pod (linux-aarch64, ubuntu-24.04-arm, +crt-static, target) | success |
| 150810472662 | pod (linux-amd64, ubuntu-latest, +crt-static, target-static) | success |
| 150810472745 | pod (macos-aarch64, macos-latest, target) | success |
| 150825527064 | build (`needs: pod`) | cancelled |
| 150825527093 | publish (`needs: build`) | cancelled |

3 of 5 pods built with their own per-platform pods. `build` never ran (dependency failed), so **no bundle was built by CI and no platform bundle was executed**.

## Windows failure — verbatim (`windows-amd64-job.log`)

Failing step: `2 Run actions/checkout@v4` (`Build pod for windows-amd64` = skipped).

```
2026-12-12T21:40:25.8797553Z [command]"C:\Program Files\Git\bin\git.exe" checkout --progress --force refs/tags/v2.0.0-alpha.1
2026-12-12T21:40:26.9287341Z warning: unable to access 'runs/subagents/20261130-151016/context-review/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados/preflight/355f2f0f5fe72287d1e20a865412872d4479f7a7963ff6ced42705c9bd038512/attempt-1/.gitattributes': Filename too long
2026-12-12T21:40:26.9306216Z ##[error]error: unable to create file runs/subagents/20261130-151016/context-review/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados/preflight/355f2f0f5fe72287d1e20a865412872d4479f7a7963ff6ced42705c9bd038512/attempt-1/manifest.json: Filename too long
2026-12-12T21:40:27.1258686Z ##[error]The process 'C:\Program Files\Git\bin\git.exe' failed with exit code 1
```

Check-run annotations (`check-runs/150810472392/annotations`):
```
[failure] The process 'C:\Program Files\Git\bin\git.exe' failed with exit code 1
[failure] unable to create file runs/subagents/20261130-151016/context-review/task-.../attempt-1/manifest.json: Filename too long
```
`git ls-files` longest paths: 243, 242, 240 characters (all under `runs/subagents/20261130-151016/…/preflight/<sha>/attempt-1/`). With the runner workspace prefix they exceed the Windows 260-character `MAX_PATH`. **Not a code or pod-build failure**: `actions/checkout` never completed, so nothing was compiled.

## macos-13 — the label has no capacity for this repo

- Job `150810472623`: `runner_name` = **empty**, `started_at` 21:40:16Z (queue time), `completed_at` 22:27:03Z (the cancel). It sat **~47 minutes with no runner assigned**; the only annotation is `[failure] The run was canceled by @jpcosec.`
- No self-hosted runners are registered (`gh api repos/jpcosec/kimun/actions/runners` → empty).
- Conclusion: `macos-13` is not viable here — GitHub-hosted Intel macOS capacity is not being granted (the sibling `macos-aarch64` job did get a runner and passed, with the standing notice "jobs targeting macOS arm64 runners may experience longer queue times"). Any matrix cell on `macos-13` blocks the run indefinitely.

## Candidate fixes — NOT applied (workflow matrix / checkout only; no tag move, no code change)

1. **Windows long paths**: add a step *before* `actions/checkout` in the `pod` job that runs `git config --system core.longpaths true` (Windows runners allow it), or pass `core.longpaths` via `git config --global` in a `run:` that precedes checkout.
2. **Sparse checkout** for the `pod` job: `actions/checkout@v4` with `sparse-checkout` limited to `pods/` (+ whatever the Rust build needs), so `runs/` never materializes on Windows. The pod job does not read `runs/`.
3. **Shrink the offending path in the tree** — the 3 longest paths all live under `runs/subagents/20261130-151016/…/preflight/<sha>/attempt-1/`; moving or dropping that directory (history rewrite or a `.gitignore` + removal) fixes Windows for every job at once. Out of scope for this task; needs an owner decision because it rewrites committed evidence.
4. **Replace the `macos-amd64` cell**: use `macos-13` → `macos-14`/`macos-15` with an x86_64 target cross-build, or mark that platform as built-locally/not-published, or drop it from the matrix and document the platform as unsupported.
5. **Reorder for fast feedback**: `needs: pod` makes one blocked cell stall everything; making the pod matrix non-blocking per platform (e.g. build bundles per successful pod, publish only complete sets) would have let the 3 succeeding pods produce artifacts.

Re-run after any of these must be a **new tag** (or a workflow_dispatch run that does not publish, per the coordinator's B2) — tag `v2.0.0-alpha.1` was not moved or deleted.

## Files here

- `jobs.txt` — per-job id/status/conclusion
- `windows-amd64-job.log` — full job log (140 lines), error at lines 90–91, 124
