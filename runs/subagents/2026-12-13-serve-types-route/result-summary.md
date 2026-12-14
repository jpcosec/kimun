# Wrapper: `schema()` answered the store-era list; `types()` answers the project

No commit. Files: `python/kimun/serve.py`, `python/tests/test_serve.py`. Probe server
(`serve --port 8792`) stopped afterwards, confirmed down.

## What the live server says (store-free project)

```
GET /schema                      -> {"models":[],"unavailable":[]}                     (store-era, empty)
GET /api/types                   -> {"value":{"types":{},"bindings":[],"validation":{…}}}  (live)
GET /ast?doc=docs/n.md           -> {"name","model","payload","sections"}               (works, no store)
GET /fields|extract|render?doc=… -> docs/missing: no projection linked to document
```

So the same class of defect `graph()` had one pass ago: the client pointed at the store-era
route and answered "nothing declared" on a project that declares things.

## The change

- **`types()`** → `GET /api/types`, unwrapping `value` (`{types, bindings, validation}`): the
  live answer to "what does this project declare".
- **`schema()`** stays on `GET /schema`, documented as `{models, unavailable}` — the store-era
  model list, empty without a store.
- **`extract(doc)`** keeps its optional model, with the reason in the docstring: without it the
  server falls back to the document's *linked projection*, a store-era link, and answers
  `docs/missing` on a store-free project (probed). Pass the model to be independent of it.

Live, through the wrapper: `types()` → `['bindings','types','validation']` with
`validation.ok? true`; `schema()` → `{'models': [], 'unavailable': []}`; `ast(doc)` →
`['model','name','payload','sections']`.

## Validation

| check | result |
|---|---|
| `test_serve.py` | 10 passed (adds `/api/types` to the route walk, the `value` unwrapping, and keeps `/schema` and `/graph` distinct) |
| suite, no `KIMUN_BIN` | **61 passed, 10 skipped** |
| suite, `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **71 passed, 0 skipped** |
| `bin/kimun include check` / `deskops graph missing` | `"warnings": []` / `No missing graph references found.` |

Log: `validation.log`.
