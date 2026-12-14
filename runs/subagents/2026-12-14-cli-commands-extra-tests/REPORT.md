# Pruebas directas de `declare`, `graph` y `fields` (comandos CLI)

Corte del 2026-12-14. `bb coverage` listaba sin prueba directa los comandos de tres grupos;
se añadieron sus tests directos (sin tocar código de producción):

- `test/kimun/face/cli/commands/declare_test.cljc`: despacho (subcomandos conocidos y
  `cli/usage`), envoltura `answer` con metadatos y `generate --check` fallando con
  `declare/generated-differs` (exit 3) solo si algún archivo difiere u queda huérfano.
- `test/kimun/face/cli/commands/graph_test.cljc`: `graph data` pasa opciones recortadas y arma
  `(graph-data …)`, nodo ausente = `graph/missing` (1), validación de argumentos y `--limit`.
- `test/kimun/face/cli/commands/fields_test.cljc`: alias `show/create/update`, despacho
  desconocido y errores de uso de `DOC`/`FIELD` antes de abrir sesión.

## Validación

- `bb test kimun.face.cli.mcp-test kimun.face.cli.commands.declare-test
  kimun.face.cli.commands.graph-test kimun.face.cli.commands.fields-test`
  → **17 tests, 568 assertions, 0 failures, 0 errors** (`test.txt`).
- `bb coverage` → **158/166 namespaces (95.2%)**, 133 direct, 156 test files
  (antes 155/166); restan 8 namespaces de `face.cli` (`code`, `models`, `pkg`, `stores`,
  `repl`, `resident`, `direct`, `code-mode-worker`).
