# Plugin mount: external packages pinned by relative path in `kimun.lock.edn`

Task: `desk/tasks/task-montar-plugins-externos-…-onto-ring1-readers-ring3.md`.
No commit. **Zero source changes**: relative `../` lock paths already worked, so the deliverable
is fixtures + tests that pin the behaviour (as the task allows: "if relative ../ lock paths
already work, your deliverable is fixture+tests pinning it").

## Resolver unchanged (verified, not assumed)

`src/kimun/lib/pkg/resolver.cljc` is untouched.

- `resolve-lock-manifest-path` (`:95`) is `(fs/path root entry-path)`, which already lets an
  entry escape the root; `discover-locked` (`:101`) then makes `:manifest-path` **absolute** when
  the target is outside the root and relative when inside, which is what
  `locked-clj-entries` (`:488`) relies on to find `pkg.edn`'s sibling `entry`.
- Probe against a temp host root: lock `[{:id fake/onto :path "../../home/…/test/fixtures/plugins/fakeonto"} …]`
  → `check-project` `{:ok true :by-origin {:bundled 21 :project 0 :locked 2}}`, findings `[]`,
  `locked-clj-entries` → both entry files.
- Live session: `declare read` → `readings [{:pattern "notes/**/*.md"
  :at {:file "locked:fake/readers/src/fake/readers.clj"} :matched 1 :propositions 2 :errors 0}]`,
  i.e. the **Ring 3 package from an external locked path loaded in-session** and its
  `(reading …)` ran over the host's Markdown. No `:retract`, no fallback, no manual classpath.

## Fixtures (in-repo, minimal fakes of the real packages)

Shape read-only from `/home/jp/proyectos/kimun-plugins/kimun-plugin-deskops/packages/deskops/{onto,readers}/pkg.edn`
(never copied wholesale, never written to):

- `test/fixtures/plugins/fakeonto/` — Ring 1: `pkg.edn` (`:id fake/onto`, `:iri`, `:entry`,
  `:requires #:vocab{rdf rdfs}`, `:provides {:ontologies …}`, `:governance`, `:sha256`) and
  `src/fake/onto.clj`: ns with `:iri/:how/:by`, two `(relation …)`, one class + `rdfs/subClassOf`.
- `test/fixtures/plugins/fakereaders/` — Ring 3: `pkg.edn` (`:requires {fake/onto vocab/rdf}`,
  `:provides {:projections …}`, `:sha256`) and `src/fake/readers.clj`: `read-notes` + one
  `(reading (files "notes/**/*.md") read-notes)` over `fake.onto` relations.

## Tests

- `test/kimun/lib/pkg/resolver_test.cljc` — new `locked-packages-resolve-by-relative-path-escaping-the-root`:
  asserts the pin starts with `..`, resolves outside the host root, `check-project` is ok with
  `{:bundled 21 :project 0 :locked 2}`, `discover-locked` returns both manifests, both
  `locked-clj-entries` are reachable, and the two failure modes still report
  (`:pkg/lock-id-mismatch`, `:pkg/lock-missing`) instead of crashing.
- `test/kimun/lib/pkg/locked_plugins_test.cljc` (new) — session level: the relative pin, the
  Ring 3 reader running in-session (`:at.file` is the locked external entry), the reading
  summary, and the counter-case that with **no** lock nothing external loads.

## Docs

`docs/v2/drafts/diseno-anillos-templates-y-paquetes.md` §3.3 ("Externos fijados"): one added
sentence — the lock path resolves against the project root and may escape it with `../`, and
its Ring 1/Ring 3 packages load like the project's. Semantics did not change; the sentence
records the property the tests now pin.

## Validation

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: 164 files, 27 packages |
| `bb test kimun.lib.pkg.resolver-test` | 9 tests, 53 assertions, 0 failures, 0 errors |
| `bb test kimun.lib.pkg.locked-plugins-test` | 3 tests, 17 assertions, 0 failures, 0 errors |
| `bb oracle` | 14 rows, 0 mismatches |
| `bin/kimun include check` | `"warnings": []` |

Absolute-path lock behaviour is untouched: the pre-existing `project-discovery-lock-and-entry-hashes`
test still passes in the same run.

## Follow-up (next task, not here)

Mounting the real `SLDB_1/deskops` desk (Ring 1 `deskops/onto` + Ring 3 `deskops/readers` +
`deskops/lifecycle`) by a relative sibling path — nothing in this pass reads or writes those
repos, and no artifact of them is committed.
