# Wrapper: `serve.graph()` was asking the wrong route

No commit. Files: `python/kimun/serve.py`, `python/tests/test_serve.py`. The probe server was
started for the test and stopped afterwards (`serve --port 8791`, confirmed down).

## The defect, seen on a live server

`Client.graph()` called `GET /graph`. On a project with propositions that route answers the
**store-era view list**, empty without a store:

```
GET /graph      -> {"ok":true,"command":"graph","data":{"documents":[],"unavailable":[]}}
GET /api/graph  -> {"ok":true,"command":"eval","data":{"root":"/tmp/gprobe","backend":"datalevin",
                    "value":{"nodes":[{"id":"api","label":"api","kind":"term",…}],"edges":[…],
                             "stats":{…}}}}
```

A client asking a kimun server for "the graph" got `documents: []`. The node/link graph — the
one `kimun graph data` prints and the graphui plugin's contract mirrors (docs/v2/18) — is
`/api/graph` (`src/kimun/face/http/routes.cljc:285` vs `:275`).

## The fix

- `graph()` → `GET /api/graph`, and **unwraps `value`**: the route is a command route over
  `eval`, so without this the caller would receive `{root backend value summary}` and have to
  know that. Falls back to the whole `data` if `value` is absent.
- `documents()` → `GET /graph`, documented as the store-era list that `graph()` is not.

Live, through the wrapper against the same server:

```
graph()     -> ['edges','nodes','stats']          nodes 4  edges 4
documents() -> ['documents','unavailable']        documents 0
```

## Validation

| check | result |
|---|---|
| `test_serve.py` | 9 passed (pins `/api/graph` for `graph()`, `/graph` for `documents()`, and the `value` unwrapping) |
| suite, no `KIMUN_BIN` | **60 passed, 10 skipped** |
| suite, `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **70 passed, 0 skipped** |
| `bin/kimun include check` / `bb lint` | `"warnings": []` / 165 files, 27 packages |

Log: `validation.log`.
