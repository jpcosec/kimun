# Las cuatro consultas nuevas de `graph` también en HTTP y MCP

Corte del 2026-12-14, sobre `ac003a17`. `graph path|order|components|similar` existían en CLI
pero no en las otras dos caras; se agregaron:

- HTTP (`face/http/routes.cljc`): `GET /api/graph/path?from&to[&relation][&directed=true]`,
  `/api/graph/order[?relation]`, `/api/graph/components[?relation]`,
  `/api/graph/similar?node[&relation][&limit]`, cada uno reenviando al mismo comando CLI.
- MCP (`face/mcp.cljc`): `kimun_graph_path`, `kimun_graph_order`, `kimun_graph_components`,
  `kimun_graph_similar`, con sus esquemas y argv (39 herramientas; antes 35).
- `06 §4` nombra las cuatro rutas nuevas y la tabla MCP sus cuatro herramientas; `mcp_test`
  espera 39 herramientas.

## Validación

- `http graph-test` + `mcp-test` + `cli graph-test` + `main-test`: 39 pruebas, 1 066 aserciones,
  0 fallos (incluye las rutas nuevas, sus parámetros obligatorios y que `06` nombra toda ruta).
- `routes-doc.txt`: `models-fields-test` (incluye `every-route-is-in-the-docs`) verde.
- `lint.txt`: `bb lint`, 166 archivos, 27 paquetes, ok.
