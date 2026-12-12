# Fix: release.yml for the v2.0.0-alpha.1 retake

Follows `result-summary.md` (run 49029692781, cancelled: windows-amd64 failed at
`actions/checkout`, macos-amd64 never got a runner, build/publish cancelled).
Only `.github/workflows/release.yml` changed (+31/−4). Build and publish jobs, versions,
matrix platform names, tags and code untouched. No commit, no tag move.

## Changes

1. **Windows long paths** — new first step in the `pod` job, before checkout:
   `if: runner.os == 'Windows'`, `shell: bash`,
   `run: git config --system core.longpaths true`.
2. **Sparse checkout** — the `pod` job's `actions/checkout@v4` now uses
   `sparse-checkout: pods`, so `runs/` (and its 243-character paths) never reaches a
   runner. The pod build reads nothing outside `pods/treesitter/` (`Cargo.toml`,
   `Cargo.lock`, `rust-toolchain.toml`, `src/`; no workspace root, no `.cargo/`).
3. **`macos-amd64` cell** — `os: macos-13` → `os: macos-latest` with
   `target: x86_64-apple-darwin` (cross-build on the arm64 image); every other cell
   carries `target: ""`. Build step is now conditional:
   - `TARGET` empty → `cargo build --release --locked`
   - `TARGET` set → `rustup target add "$TARGET"` then
     `cargo build --release --locked --target "$TARGET"`
   "Show what was built" and the `upload-artifact` path both insert the target subdir
   when present (`target/x86_64-apple-darwin/release/…` vs `target/release/…`).

## Validation (local, no bb, no cargo build)

- `python3 -c "yaml.safe_load(...)"` → parses; `jobs: [pod, build, publish]`;
  pod steps: `Long paths on Windows`, `actions/checkout@v4`, `Build pod for …`,
  `Show what was built`, `actions/upload-artifact@v4`.
- Matrix as loaded: `linux-amd64/ubuntu-latest/''`, `linux-aarch64/ubuntu-24.04-arm/''`,
  `macos-amd64/macos-latest/'x86_64-apple-darwin'`, `macos-aarch64/macos-latest/''`,
  `windows-amd64/windows-latest/''`.
- `bash -n` on the build snippet → rc 0; on the show snippet → rc 0.
- Dry run of the branch logic, printing only:
  - `TARGET=""` → `cargo build --release --locked`,
    path `pods/treesitter/target/release/pod-kimun-treesitter`
  - `TARGET="x86_64-apple-darwin"` → `rustup target add x86_64-apple-darwin && cargo build
    --release --locked --target x86_64-apple-darwin`,
    path `pods/treesitter/target/x86_64-apple-darwin/release/pod-kimun-treesitter`

## Not done here (coordinator)

- Commit the workflow change, then delete and re-push tag `v2.0.0-alpha.1` at that commit
  (the current tag still points at `db5bef4f`, which ships the old workflow).
- `build`/`publish` unchanged: `build` still `needs: pod` and still verifies the
  linux-amd64 bundle only; the other four platforms are built, not executed.
