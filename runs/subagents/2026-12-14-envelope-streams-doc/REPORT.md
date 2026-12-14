# `06 §1` decía que `stores heartbeat` era el único comando que transmite

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §1` afirmaba «Todo comando escribe un
valor en stdout» y «`stores heartbeat` es el único comando que escribe una secuencia»; el
README ya dice que `mcp` también transmite (una línea JSON-RPC por respuesta). Se corrigieron
las dos frases para nombrar las dos excepciones (`stores heartbeat` NDJSON, `mcp` JSON-RPC).

## Validación

- `check_06.py` + `diff.txt`: la sección ya no dice «único» y nombra `stores heartbeat`, `mcp`
  y JSON-RPC; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
