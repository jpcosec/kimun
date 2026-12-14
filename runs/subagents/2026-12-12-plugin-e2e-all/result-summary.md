# Plugin E2E: los 11 paquetes de kimun-plugins montados sobre kimun (2026-12-12)

Coordinator probe, read-only against the plugin repos (nothing written under
`/home/jp/proyectos/kimun-plugins/*` or SLDB_1). Published bundle
`kimun-2.0.0-alpha.1-linux-amd64` (`env -i PATH=/usr/bin:/bin`), temp host `/tmp/hostall`
(git repo, `kimun/app.clj`, `kimun.lock.edn` pinning by relative path
`../../home/jp/proyectos/kimun-plugins/...`).

## pkg check — all packages from specir + marcado + surface

```
by-origin: {:bundled 21, :project 0, :locked 7}
by-ring: {1 23, 2 0, 3 2, 4 3}
checked: 28
findings: []
ok: true
```

7 locked packages: `specir/onto`, `specir/views`, `specir/cli`, `marcado/onto`,
`marcado/readers`, `marcado/cli`, `surface/ui`. (The 4 `deskops/*` packages were
verified the same way earlier today: pkg check ok + readers extracting the real
deskops Board.md, 46 reading propositions, 0 errors.)

## Governed CLI plugins registered in-session

`kimun plugins list` → `summary: {:total 25, :base 22, :governed 3}`:

- `specir` (origin :governed, at `locked:specir/cli/src/specir/cli.clj`):
  add, capabilities, check, impact, link, trace.
- `marcado` (origin :governed, at `locked:marcado/cli/src/marcado/cli.clj`):
  anchors, export, show, validate.
- `surface` (origin :governed, at `locked:surface/ui/src/surface/ui.clj`): info.

## Governed commands executed

- `kimun specir capabilities` → `capabilities: []`, `count: 0`, exit 0 (empty host).
- `kimun marcado validate` over a temp markdown → `valid: true`, `diagnostics: []`, exit 0.
- `kimun marcado anchors` → `anchors: []` (probe markdown did not use the plugin's
  marker syntax; command itself runs).

## Conclusion

Every package that exists in `/home/jp/proyectos/kimun-plugins/*` (deskops 4 +
specir 3 + marcado 3 + surface 1 = 11) mounts on kimun by relative lock path with
correct ring placement. Missing plugins: pron and graph_ui have no package yet.
