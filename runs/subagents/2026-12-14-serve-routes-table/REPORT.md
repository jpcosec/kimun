# `06 §4`: la tabla de rutas de `serve` al día (43 rutas)

Corte del 2026-12-14. El merge de snapshot 4 trajo las rutas nuevas de `serve` (grafo de
declaraciones, modelos declarados, doctor) pero la tabla de §4 seguía con 25 rutas; la
comprobación con `routes.cljc` (`runs/subagents/2026-12-14-serve-routes-doc/check_serve_routes.py`)
daba 18 rutas ausentes:

- `GET /doctor`;
- los 14 nodos de `/api/graph/{node,edges-from,edges-to,neighbors,descendants,parent,roots,cycles,export,find,path,order,components,similar}`;
- `GET /api/models`, `/api/models/show`, `/api/models/check`.

Se agregaron a la tabla de §4 (con su descripción) y la nota de «vivo el 2026-12-13» pasa de
35 a 43 rutas. `check_serve_routes.py`: 43 en el código, 43 en la tabla, faltan [], sobran [].
