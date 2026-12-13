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

`run(argv, binary=…)` → `$KIMUN_BIN` → `kimun` on `PATH` → this checkout's `bin/kimun`
(development convenience: `python/` lives inside the kimun repository).

## Tests

```
python3 -m pytest python/tests -q              # fake binary: no kimun installation needed
KIMUN_BIN=/path/to/kimun python3 -m pytest python/tests -q   # + real-binary smoke
```

The fake binary in `tests/conftest.py` is a double for the *process boundary* only: every
wrapper runs a real subprocess and parses real JSON.
