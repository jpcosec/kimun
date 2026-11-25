## REFORMULACION

Tarea de código ejecutable. **Propósito:** conectar las vistas Documento y Anchorings de `prototypes/kimun-web` con archivos reales del proyecto de forma modular. **Resultado:** `declared_anchors.cljc` emite `:lines [start end]` usando `:spans`; se crean `path_guard.py`, `mcp_client.py` y `server.py` en el bridge; se crean adaptadores JS; se agregan pruebas y un `REPORT.md`. **Repo:** `/mnt/ssd/proyectos/kimun` (deducido de la cwd; el input solo usa rutas relativas). **Límites:** `.clj` se lee como archivo entero (`at "ruta.clj"`); los anclajes estructurales `defn` quedan fuera y pertenecen a `task-resolver-anclajes-estructurales-de-clojure`; el bridge HTTP es de solo lectura; `path_guard` confina al root y rechaza `..`, absolutas, symlinks escapados, `.git` y `.kimun`.

## AMBIGUEDADES

1. “confinamiento estricto al root del proyecto”: no define cuál es ese root; obliga a inventar cwd, variable o configuración.
2. “cliente JSON-RPC persistente sobre bin/kimun mcp”: no especifica métodos, framing, timeouts ni reconexión; obliga a inventar el contrato.
3. “server.py (HTTP JSON de solo lectura)”: no define endpoints, puerto, esquema ni errores; obliga a inventar la API.
4. “crear el puerto src/adapters/{demoDataSource,kimunBridgeDataSource}.js”: la ruta no coincide con `files`, que lista `prototypes/kimun-web/src/adapters/kimunBridgeDataSource.js`, y `demoDataSource` no aparece; obliga a inventar ubicación y archivo.
5. “mostrar estado sin coincidencia (:unresolved/:missing)”: no define cuándo aplica cada estado; obliga a inventar su semántica.
6. “evidencia en runs/subagents/YYYY-MM-DD-conectar-anchorings/REPORT.md”: deja una fecha literal y una subruta sin precisar; obliga a inventar la ruta exacta.

## DRY-RUN

**Lecturas previstas:** TaskDoc; salida de `task-aplicar-astryx-y-mostrar-codigo`; `declared_anchors.cljc` y su test; archivos del bridge; adaptadores, `AppShell`/`AnchorsWorkbench`; `bin/kimun`. **Cambios previstos:** añadir `:lines` con `capture/aligned-spans`; crear los tres módulos Python y `test_bridge.py`; crear adaptadores JS y cablear la UI; generar `REPORT.md`. **Dependencias:** `depends_on: task-aplicar-astryx-y-mostrar-codigo`, pod treesitter, `bin/kimun`, Python, npm/Vitest. **Validaciones futuras:** `bb test`, `bb lint`, `bb oracle` bajo `flock`/`memcap`; `python3 -m unittest discover...`; `npm test` y `npm run build`. Nada se ejecuta en este nodo.

## FUTURO

El nodo predecesor debe entregar el estado aplicado de Astryx y visualización de código. Un humano o nodo responsable debe resolver el root, el contrato JSON-RPC/HTTP, la ubicación de adaptadores y la semántica de estados. `task-resolver-anclajes-estructurales-de-clojure` cubre los `defn`. La revisión humana acepta la evidencia de `REPORT.md`.
