# Wrapper: `save()` sent a body the route rejects; `query`/`eval_` confirmed working

No commit. Files: `python/kimun/serve.py`, `python/tests/test_serve.py`. Probe server
(`serve --port 8793`) stopped afterwards, confirmed down.

## What the live server accepts (probed)

```
POST /db/query {"query":"(summary)"}      -> ok, value {relations 2, propositions 4, …}
POST /api/eval {"code":"(count …)"}       -> ok, value 4
POST /save {"doc":"docs/n.md", payload}   -> serve/path-outside-project: a name cannot contain separators
POST /save {"doc":"n", payload}           -> projection/unknown: no projection matches path `n`
POST /save {"doc": …}                     -> serve/bad-body: expected {changes: […]}
```

So the route's contract is `{doc, payload}` — a **name**, not a path, plus the payload, or the
batch `{changes: [{id, action: create|update, model?, payload, expected?}]}`
(`src/kimun/face/http/views.cljc:197-213`). The wrapper sent `{doc}` alone.

## The change

- `save(doc, payload)` → `{doc, payload}`; a missing payload raises `ValueError` **before**
  any request (the route would answer `serve/bad-body`); the docstring records the name rules
  and both server errors (`serve/path-outside-project`, `projection/unknown`).
- `apply_changes(changes)` → the batch form, rejecting an action that is not `create`/`update`
  locally for the same reason.
- `query()`/`eval_()` were already right: verified against the live server, not assumed.

Live, through the wrapper: `query('(summary)')` → `{backend, root, summary, value}`;
`eval_('(count …)')` → `value 4`; `save('docs/n.md', …)` → `KimunError serve/path-outside-project`;
`save('n', …)` → `KimunError projection/unknown`; `save('n')` → `ValueError`.

## Validation

| check | result |
|---|---|
| `test_serve.py` | 12 passed (+2: save needs a payload; batch sends `changes` and rejects a bad action) |
| suite, no `KIMUN_BIN` | **63 passed, 10 skipped** |
| suite, `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **73 passed, 0 skipped** |
| `bin/kimun include check` | `"warnings": []` |

Log: `validation.log`.
