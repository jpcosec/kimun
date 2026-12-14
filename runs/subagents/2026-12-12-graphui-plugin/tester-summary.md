# Tester validation — graphui plugin (2026-12-12)

Independent, read-only on the plugin repo. No edits outside this file. MemAvailable 5.0 GiB.
Bundle used: `/tmp/kimun-a2/kimun-2.0.0-alpha.2-linux-amd64/bin/kimun` (bundled bb+jar+pod).

## Verdict: PASS — 3/3

### 1. Plugin repo — PASS

- `/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui`, single commit `7f1bb71` with **no
  parent** (`git log --format='%h %p'` → empty parent, `rev-list --count` = 1) = initial commit.
- `git status --porcelain` → **0 lines**, tree clean.
- Contents: `kimun.lock.edn`, `packages/graphui/onto/{pkg.edn,src/graphui/onto.clj}` (Ring 1),
  `packages/graphui/cli/{pkg.edn,src/graphui/cli.clj}` (Ring 4, `:provides {:commands
  [graphui/snapshot]}`), `README.md`.

### 2. Rebuilt temp host — PASS (tester's own, not the evidence host)

`/tmp/graphui-tester-host`: `kimun.lock.edn` pinning `graphui/onto` and `graphui/cli` by
`../../home/jp/proyectos/kimun-plugins/kimun-plugin-graphui/packages/graphui/{onto,cli}`, plus
`kimun/app.clj` with the host's **own** relations (`app/owns`, `app/calls`, `app/titled`) and 3
facts (`app/api→app/db`, `app/api→app/worker`, `app/api` titled "API surface").

### 3. `env -i` runs with the published bundle — PASS

- `env -i <bundle>/bin/kimun pkg check --format json` → exit **0**,
  `ok: true`, `by-origin {bundled 21, project 0, locked 2}`, `findings: []`.
- `env -i <bundle>/bin/kimun graphui snapshot --format json` → exit **0**, envelope `ok: true`
  (no `:exit` key on success envelopes; process code 0):
  - `metadata.snapshot_version` = **`kimun-graphui-1`** ✔
  - nodes **4**, edges **3** (non-empty) and they are exactly the host's terms/relations:
    `lit:"API surface"`, `term:app/api`, `term:app/db`, `term:app/worker`;
    `relation_type` ∈ {`app/calls`, `app/owns`, `app/titled`} ✔
  - **no `position` key**: node keys `{id,label,metadata,node_type}`, edge keys
    `{source,target,relation_type,metadata}`; the only `position` substring in the JSON is inside
    `metadata.proposition`. ✔

## Notes

- Ran fully under `env -i` (no PATH/HOME): the launcher locates bb/jar/pod relative to itself, so
  the published bundle is self-sufficient — confirmed.
- Host recreated by the tester rather than reusing `/tmp/graphui-host` from the evidence dir.
