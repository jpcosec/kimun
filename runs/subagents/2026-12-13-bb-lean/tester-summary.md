# bb lean (formal verification) — Tester run 2026-12-13

MemAvailable 8.4 GiB before the run (guard 3 GiB not hit). `flock /tmp/kimun-bb.lock` held.
Full output: `bb-lean.txt`.

## Verdict: PASS

- **exit code: 0** (bb `lean` task propagates `lake build`'s exit).
- **Output (1 line, complete):** `Build completed successfully (16 jobs).`
- **`sorry` count: 0** — `grep -rn sorry formal/lean/Kimun` → 0; `grep -rn sorry formal/lean
  --include=*.lean` → 0. No `admit`/`error`/`warning` lines in the log.
- Project: `formal/lean` (toolchain `leanprover/lean4:v4.36.0`), 7 `.lean` files
  (`Kimun.lean` + `Anchoring/Canon/Classes/Incremental/Projection/Rings`), 41 `theorem|lemma`
  declarations.

## Notes

- The single output line is a up-to-date `lake build`: every `.olean` in
  `.lake/build/lib/lean/Kimun` is newer than its `.lean` source (e.g. `Incremental.lean`
  21:04:57 → olean 21:04:58), so nothing was stale and nothing was rebuilt.
- Proofs were not recompiled from scratch this run; verification is the cached artifact plus a
  zero-`sorry` source grep.
