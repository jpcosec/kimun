# kimun (Python)

Wrapper over the `kimun` CLI and its `serve` HTTP routes. Contract: `docs/v2/18` §5–§6.

Two rules, everywhere: **subprocess and envelope, never a Clojure import**, and **no state of
its own** — the project (or desk) is the only state, and `KimunError` is the single place an
envelope's error becomes a Python exception.

```python
from kimun import declare, ingest, models, serve
from kimun.cli import KimunError

propositions = declare.read("/path/to/project")          # kimun declare read
store = ingest.ingest_v1("/path/to/.sldb", project="/tmp")  # kimun stores ingest --from-v1
health = serve.client("http://127.0.0.1:8787").health()  # GET /health
```

## Binary resolution

`run(argv, binary=…)` → `$KIMUN_BIN` → **this checkout's `bin/kimun` when the package lives in
one** → `kimun` on `PATH` → this checkout's `bin/kimun`.

The order flips because the two situations are different:

- **developing** (the package sits in a kimun checkout): the wrapper must talk to the code you
  are editing, so the checkout's `bin/kimun` wins and a stale installed bundle cannot shadow
  it. `2.0.0-alpha.1`'s `include check` prints nothing and exits 0, which used to surface as a
  cryptic `no JSON envelope`; the wrapper now names the binary and sets `:empty-stdout` when a
  run says nothing at all.
- **installed** (site-packages, no `bin/kimun` next to it): `PATH` is the deployment's answer.

Pin `KIMUN_BIN` whenever the version has to be explicit.

## Tests

```
python3 -m pytest python/tests -q              # fake binary: no kimun installation needed
KIMUN_BIN=/path/to/kimun python3 -m pytest python/tests -q   # + real-binary smoke
```

The fake binary in `tests/conftest.py` is a double for the *process boundary* only: every
wrapper runs a real subprocess and parses real JSON.
