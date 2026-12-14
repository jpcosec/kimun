# Tester validation — first release v2.0.0-alpha.1 (2026-12-12)

Independent verification, read-only. No local `bb`. MemAvailable 4.6 GiB at start.
Repo `jpcosec/kimun`. Release: https://github.com/jpcosec/kimun/releases/tag/v2.0.0-alpha.1

## Verdict: PASS (1 flag: `isPrerelease=false` on an alpha tag)

### 1. Release metadata — PASS

- `tagName` = `v2.0.0-alpha.1`, `isDraft` = false, `targetCommitish` = `main`.
- 6 assets, all `uploaded`, no per-asset digest in metadata:
  - `kimun-2.0.0-alpha.1-linux-aarch64.tar.gz` 32 770 780
  - `kimun-2.0.0-alpha.1-linux-amd64.tar.gz` 30 722 027
  - `kimun-2.0.0-alpha.1-macos-aarch64.tar.gz` 30 911 893
  - `kimun-2.0.0-alpha.1-macos-amd64.tar.gz` 30 252 716
  - `kimun-2.0.0-alpha.1-windows-amd64.zip` 31 167 571
  - `SHA256SUMS` 528
- **Flag**: `isPrerelease` = **false** for a `-alpha.1` tag.

### 2. Workflow run `49036013977` — PASS

- Run conclusion: `success`.
- Jobs, all `success`: `pod (linux-amd64 … target-static)`, `pod (macos-amd64 …
  x86_64-apple-darwin)`, `pod (linux-aarch64 … crt-static)`, `pod (windows-amd64 …
  pod-kimun-treesitter.exe)`, `pod (macos-aarch64 … target)`, `build`, `publish`.
- 5 pod matrix jobs + build + publish = 7 jobs, 0 failures.

### 3. SHA256SUMS — PASS

Downloaded to `/tmp/kimun-rel-verify`. Exactly 5 bundle lines (528 bytes):

```
153485dba14cf81583bbb4499589c531909216babf322e87674900baeaf65a77  kimun-2.0.0-alpha.1-linux-amd64.tar.gz
c463f6cf8114e70638ccf1d0b3b09b5809b88f5ff36774b2e69531b80e9d876d  kimun-2.0.0-alpha.1-linux-aarch64.tar.gz
16412f85a20d9a45d13af1875118fd253f4dc2a85c66b82569b4ff4780f4e013  kimun-2.0.0-alpha.1-macos-amd64.tar.gz
0b482f093ebca2b95d8584bea8fd3d3791d630ef695e38afe08728055a112fed  kimun-2.0.0-alpha.1-macos-aarch64.tar.gz
2f6b49addcaabd037d0bd57f9f8c6c371368e0d9836dfe3d126652f256133652  kimun-2.0.0-alpha.1-windows-amd64.zip
```

- One bundle downloaded (`linux-amd64`, 30 722 027) and `sha256sum -c`: **OK**.

### 4. Tag target — PASS

- `git rev-parse a8c12469^{commit}` = `a8c1246945eec3f56c82cad52e9b4d011fdc46bf`.
- `git ls-remote origin refs/tags/v2.0.0-alpha.1` = `a8c1246945eec3f56c82cad52e9b4d011fdc46bf`
  — exact match.

## Notes

- Only one of five bundles was digest-checked locally (linux-amd64); the other four match the
  asset sizes in the release metadata but their SHA was not recomputed.
- `isPrerelease=false` is the single discrepancy with the `alpha.1` naming.
