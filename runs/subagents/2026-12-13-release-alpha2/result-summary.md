# Release v2.0.0-alpha.2 — run 49077042645 (published)

- Run: https://github.com/jpcosec/kimun/actions/runs/49077042645
- Head `1c0ed820` · ref `v2.0.0-alpha.2` · event `push` · **conclusion: success**
- 06:31:04Z → 06:46:09Z (~15 min, no re-push, no fixes)

## Jobs — all 7 green

| job | conclusion |
|---|---|
| pod (linux-amd64, +crt-static, target-static) | success |
| pod (linux-aarch64, ubuntu-24.04-arm, +crt-static) | success |
| pod (macos-amd64, macos-latest, x86_64-apple-darwin) | success |
| pod (macos-aarch64, macos-latest) | success |
| pod (windows-amd64, windows-latest) | success |
| build (`bb lint` + `bb test` + `bb oracle`, bundles, linux-amd64 run) | success |
| publish | success |

`build` was the long pole (~11 min: full suite with the Lean toolchain now installed);
`publish` waited on the `release` environment and finished ~30 s after approval.

## Environment approval

- `GET …/runs/49077042645/pending_deployments` → one environment, `id 21430734706`, name
  `release`.
- `POST …/pending_deployments` with
  `{"environment_ids":[21430734706],"state":"approved","comment":"self-review, owner-authorized 2026-12-12"}`
  → deployment `8508514562` for `ref v2.0.0-alpha.2`.
- Publish then ran to success; no further approval was requested.

## Release

https://github.com/jpcosec/kimun/releases/tag/v2.0.0-alpha.2 — `isPrerelease: false`
(no prerelease flag in the workflow, unchanged).

| asset | bytes |
|---|---|
| kimun-2.0.0-alpha.2-linux-amd64.tar.gz | 30 726 224 |
| kimun-2.0.0-alpha.2-linux-aarch64.tar.gz | 32 774 342 |
| kimun-2.0.0-alpha.2-macos-amd64.tar.gz | 30 256 524 |
| kimun-2.0.0-alpha.2-macos-aarch64.tar.gz | 30 916 520 |
| kimun-2.0.0-alpha.2-windows-amd64.zip | 31 172 168 |
| SHA256SUMS | 528 |

6 assets, all named `alpha.2`, all 5 platforms with their per-platform pods; only linux-amd64
is executed by CI (`build` steps 12-13), as before.

This release carries what alpha.1 predates: `stores ingest --from-v1` (RS1 reader), the
`python/kimun` wrapper surface, the doc-truth pass, and the spec-export top-level `initial`
fix — plus the CI fixes from the alpha.1 attempts (sparse `pods` checkout, Windows
`core.longpaths`, `macos-amd64` cross-build, Lean toolchain in `build`).

Raw: `run.log`.
