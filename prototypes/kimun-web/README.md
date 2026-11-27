# kimun-web

Interfaz web de **Kimun** construida sobre el sistema de diseño **Astryx** de Meta (`@astryxdesign/core` y `@astryxdesign/richtext`, temas `neutral` y `stone`, modo claro/oscuro), **`@xyflow/react`** y el bridge HTTP Python (`bridge/server.py`) conectado a `kimun mcp` + un REPL S-expression persistente (`kimun repl`).

## Superficies

1. **IDE & S-Expr** (`IdeWorkspace`): explorador de archivos del proyecto (`Clojure`, `Markdown` y `kimun/`), visor de código con numeración de líneas y resaltado de anclajes (`CodeBlock`), AST compactado, lista de anchorings declarados (`Resuelto`, `Cambió`, `Sin coincidencia`), proposiciones asociadas y consola REPL Clojure persistente con toggle de escritura.
2. **Grafo BD** (`GraphWorkspace`): proyección del grafo real del Kernel DB (`nodes` y `edges` vía `kimun_graph_data`), filtro por relación y clase de nodo, modo vecindad, inspector de aristas incidentes y saltos directos a IDE, Autoría o REPL.
3. **Autoría & Bloques** (`AuthorWorkspace`): servicio de descomposición y recomposición estructural sobre Markdown (edición por bloques con `@astryxdesign/richtext` Lexical o fuente Markdown) y Clojure (`ns`, `defn`, `def`, docstrings), más declaración atómica de `(type-of (at ...) Tipo)` hacia `kimun/*.clj`.
4. **Tipos, Plugins & Recetas** (`CatalogWorkspace`): validación de tipos universales (`check-types`), catálogo de formas S-expression SDK + Kernel REPL con botón `"Probar en REPL"`, inventario de plugins registrados y previews in-memory de `(generated ...)` con procedencia de bloques (`Ver anclaje`).

## Desarrollo local

1. Levanta el bridge apuntando al repositorio que quieres inspeccionar/editar (por defecto writable; añade `--read-only` si solo quieres explorar):

```bash
KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter \
  python3 prototypes/kimun-web/bridge/server.py --root . --port 8788
```

2. Inicia Vite en `prototypes/kimun-web` (hace proxy de `/api/*` a `http://127.0.0.1:8788`):

```bash
cd prototypes/kimun-web
npm install
npm run dev
```

También puedes pasar `?bridge=http://127.0.0.1:<puerto>` en la URL.

## Verificación

```bash
cd prototypes/kimun-web
npm test
npm run build
KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter npm run test:e2e
```
