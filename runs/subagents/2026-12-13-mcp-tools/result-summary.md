# `docs/v2/06` §3: la tabla de herramientas MCP estaba a diez filas de la verdad

No commit. Un documento (`docs/v2/06-superficies-y-cli.md`, sección `mcp`) más la sesión
grabada en `mcp-session.jsonl`.

## Verificado en vivo, no leído

`bin/kimun mcp` sobre el fixture `/tmp/gprobe`, cuatro mensajes JSON-RPC por stdio:

```
initialize  -> protocolVersion 2024-11-05, capabilities {tools {}},
               serverInfo {name kimun, version 2.0.0-alpha.2}
tools/list  -> 29 tools
tools/call kimun_declare_read {}          -> el envelope de siempre en content[{type text, text}]
tools/call kimun_graph_data {limit 2}     -> idem, command "graph data"
```

## El hueco

La tabla de §3 listaba **19** herramientas (ya incluía la familia `graph_*`); el servidor
anuncia **29**. Faltaban diez, todas vivas:

`kimun_declare_preview` (`paths?`), `kimun_eval` (`code`, read-only), `kimun_eval_write`
(`code`, el `readOnlyHint: false`), `kimun_sexpr_catalog`, `kimun_code_catalog`,
`kimun_code_eval` (`code`), `kimun_plugins_list`, `kimun_types_list`, `kimun_types_check`,
`kimun_types_compact` (`paths?`).

Añadidas con su comando equivalente, y una línea que fija la autoridad: **la tabla es una
muestra y `tools/list` manda** (29 el 2026-12-13), con la forma del protocolo que la sesión
grabada demuestra.

## Validación

| check | result |
|---|---|
| tabla del doc vs `tools/list` | **29 = 29, idénticas** (`diff` vacío) |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| `bb lint` | versions ok; rings and docstrings ok |

Sesión cruda: `mcp-session.jsonl` (4 respuestas), log: `validation.log`.
