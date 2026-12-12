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

---

# Run 2 — 49034513800 (after the workflow fix): pods green, build red (Lean absent in CI)

- Run: https://github.com/jpcosec/kimun/actions/runs/49034513800
- Id **49034513800** · event `push` · ref `v2.0.0-alpha.1` · head **86184207** (workflow fix commit)
- Final: **completed / failure** (22:28:47Z → 22:42:46Z, ~14 min). Tag untouched, **no release published**
  (`gh release view v2.0.0-alpha.1` → `release not found`).

## Job conclusions

| job | conclusion |
|---|---|
| pod (linux-amd64, ubuntu-latest, +crt-static, target-static) | **success** |
| pod (linux-aarch64, ubuntu-24.04-arm, +crt-static, target) | **success** |
| pod (macos-amd64, macos-latest, x86_64-apple-darwin) | **success** ← was unrunnable on macos-13 |
| pod (macos-aarch64, macos-latest, target) | **success** |
| pod (windows-amd64, windows-latest) | **success** ← was `Filename too long` |
| build (`id 150826522346`) | **failure** |
| publish | skipped (never reached environment approval) |

The workflow fix worked: **5/5 pods built**, including Windows (sparse `pods` checkout +
`core.longpaths`) and macos-amd64 (cross-compiled `x86_64-apple-darwin` on `macos-latest`).
No environment approval was needed or attempted — `publish` was skipped behind `build`.

## build failure — verbatim

Failing step: `10 Run bb lint && bb test && bb oracle` (steps 11–13 skipped, including
"Build multi-platform release bundles" and "Verify linux-amd64 bundle carries its pod").

```
FAIL in (cli-pkg-init-clj-and-ui-pass-check-and-lean) (test/kimun/lib/pkg/governance_test.cljc:79)
pkg init clj builds valid multi-ring repo with Lean proof
{:ok false, :error {:type "pkg/check-failed", :message "1 package violation(s) found",
  :data {:findings [{:code :pkg/lean-missing-tool, :pkg demo-domain/onto, ...}]}}}
expected: (true? (:ok chk))
  actual: (not (true? false))
...
5 failures, 0 errors.
{:test 789, :pass 7426, :fail 5, :error 0, :namespaces 134}
##[error]Process completed with exit code 1.
```

The 5 failures are all the same deftest and the same finding code, `:pkg/lean-missing-tool`
(2 cases × assertions, both `demo-domain/onto` and `demo-ui/ui`): **the CI runner has no Lean
toolchain**. `release.yml` sets up Babashka, Python and uv but nothing installs `elan`/`lean`/`lake`
(grep for `lean|lake|elan` in the workflow: no matches), while the local machine has
`/home/jp/.elan/bin/{lean,lake}` — which is why the suite is green locally (789/7460) and red in CI.

- Not a code defect and not caused by the workflow fix: everything before `bb test` passed, and
  the pod matrix (the part the fix touched) is fully green.
- Not fixed here (STOP rule): no code change, no workflow change, no tag move.

## Candidate fixes — NOT applied

1. Install the Lean toolchain in the `build` job (e.g. `leanprover/lean-action` or
   `elan-init.sh` with the `lean-toolchain` pinned version) before step 10, so
   `pkg/lean-missing-tool` cannot fire. Closest to "CI == local".
2. Or skip/deselect the Lean-dependent assertion in CI via an explicit, documented flag
   (weakens the gate: not recommended for a release build).
3. Whichever is chosen, the retake needs a **new commit + retag** of `v2.0.0-alpha.1` again;
   the tag stays where it is until then.

Log: `run2-build-job.log` (1151 lines; first failure at line 901, summary at line 1134).

---

# Fix 2 — Lean toolchain in the `build` job (for the next retake)

Run 2 (49034513800) was green on all 5 pods and failed only at `bb lint && bb test && bb oracle`
with `:pkg/lean-missing-tool`: no Lean toolchain on the runner. `release.yml` set up Babashka,
Python and uv but never Lean; the local machine has elan with
`formal/lean/lean-toolchain` = `leanprover/lean4:v4.36.0`.

## Change: `.github/workflows/release.yml`, build job (+7)

New step **before** "Create semantic adapter venv and run adapter tests" (and therefore before
the `bb lint && bb test && bb oracle` step):

```yaml
      # bb test runs kimun.lib.pkg.governance-test, which fails with
      # :pkg/lean-missing-tool when no Lean toolchain is on PATH (run 49034513800).
      # elan reads the pinned formal/lean/lean-toolchain; same action as ci.yml:43.
      - name: Install Lean toolchain (elan)
        uses: leanprover/lean-action@v1
        with:
          lake-package-directory: formal/lean
```

**Why `leanprover/lean-action@v1` and not `curl … elan-init.sh | sh`:** the action is already the
repo's reviewed pattern (`ci.yml:43`, lean job) and installs elan from `formal/lean/lean-toolchain`
without a pipe-to-shell. (The curl form `sh -s -- -y --default-toolchain <toolchain>` is valid
elan-init usage too — it satisfies the alternative — but it duplicates what ci.yml already trusts.)

The action puts `~/.elan/bin` on PATH, so no `GITHUB_PATH` line is needed; the pinned toolchain is
read from `formal/lean/lean-toolchain` (`leanprover/lean4:v4.36.0`) rather than hardcoded.

## Validation (local, no bb, no cargo, no Lean install)

- `python3 -c "yaml.safe_load(...)"` → parses; jobs `[pod, build, publish]`.
- build step order confirmed: `… Stage pods and expose linux-amd64 pod to tests` →
  `Install Lean toolchain (elan)` → `Create semantic adapter venv and run adapter tests` →
  `bb lint && bb test && bb oracle` → tag check → bundles → verify.
- Nothing else touched: `pod` and `publish` jobs, matrix, versions, tags, code unchanged.

## Still pending (coordinator)

Commit + retag `v2.0.0-alpha.1` again so the run picks up this step; the tag stays at `86184207`
until then, and no release exists yet.

---

# Run 3 — 49036013977 (Lean step in): RELEASED

- Run: https://github.com/jpcosec/kimun/actions/runs/49036013977
- Id **49036013977** · event `push` · ref `v2.0.0-alpha.1` · head **a8c12469** (Lean step in build)
- Final: **completed / success** (22:43 → 22:57). Run 2's `:pkg/lean-missing-tool` did not recur.

## Job conclusions — all green (7/7)

| job | conclusion |
|---|---|
| pod (linux-amd64, ubuntu-latest, +crt-static, target-static) | success |
| pod (linux-aarch64, ubuntu-24.04-arm, +crt-static, target) | success |
| pod (macos-amd64, macos-latest, x86_64-apple-darwin) | success |
| pod (macos-aarch64, macos-latest, target) | success |
| pod (windows-amd64, windows-latest) | success |
| build (bb lint + bb test + bb oracle, bundles, linux-amd64 verify) | success |
| publish | success |

`build`: 789 tests / 7460 assertions green in CI with the Lean toolchain present; the
multi-platform bundles built and the linux-amd64 bundle ran with its own pod.

## Environment approval (publish gate)

- `GET actions/runs/49036013977/pending_deployments` → one environment, `id 21430734706`,
  name `release`, reviewer `jpcosec`, `current_user_can_approve: true`.
- The `-f environment_ids[]=…` form was rejected (`422`, "For 'items', … is not an integer");
  approved with a JSON body instead:
  `POST …/pending_deployments {"environment_ids":[21430734706],"state":"approved","comment":"self-review, owner-authorized 2026-12-12"}`.
- Deployment `8503435489` created for `ref v2.0.0-alpha.1`, sha `a8c1246945eec3f56c82cad52e9b4d011fdc46bf`;
  publish then ran to success (~35 s).

## Release

- https://github.com/jpcosec/kimun/releases/tag/v2.0.0-alpha.1
- `isPrerelease: false` (as published by softprops; no prerelease flag is set in the workflow)

| asset | size (bytes) |
|---|---|
| kimun-2.0.0-alpha.1-linux-amd64.tar.gz | 30 722 027 |
| kimun-2.0.0-alpha.1-linux-aarch64.tar.gz | 32 770 780 |
| kimun-2.0.0-alpha.1-macos-amd64.tar.gz | 30 252 716 |
| kimun-2.0.0-alpha.1-macos-aarch64.tar.gz | 30 911 893 |
| kimun-2.0.0-alpha.1-windows-amd64.zip | 31 167 571 |
| SHA256SUMS | 528 |

All 5 platforms carry per-platform pods. Only linux-amd64 is executed by CI (steps 12-13 of
`build`); the other four are built and published, not run.

## Fixes that made this pass

1. `pod` job: sparse `pods` checkout + `core.longpaths` on Windows (run 1 lost windows-amd64 at
   checkout) and `macos-amd64` cross-built as `x86_64-apple-darwin` on `macos-latest` (macos-13
   never scheduled).
2. `build` job: `leanprover/lean-action@v1` on `formal/lean` (run 2's `:pkg/lean-missing-tool`).
