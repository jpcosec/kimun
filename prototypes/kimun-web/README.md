# kimun-web

Interfaz web de **Kimun** construida sobre el sistema de diseño **Astryx** de Meta (`@astryxdesign/core` y `@astryxdesign/richtext`, temas `neutral` y `stone`, modo claro/oscuro), **`@xyflow/react`** y el bridge HTTP Python (`bridge/server.py`) conectado a `kimun mcp` + un REPL S-expression persistente (`kimun repl`).

## Superficies

1. **IDE & S-Expr** (`IdeWorkspace`): explorador de archivos del proyecto (`Clojure`, `Markdown` y `kimun/`), visor de código con numeración de líneas y resaltado de anclajes (`CodeBlock`), AST compactado, lista de anchorings declarados (`Resuelto`, `Cambió`, `Sin coincidencia`), proposiciones asociadas y consola REPL Clojure persistente con toggle de escritura.
2. **Grafo por foco** (`GraphView`): la vecindad de una referencia (`POST /api/view`), una vista declarada (`view:<nombre>`) o una query Datalog, agrupada por jerarquía (grupos y nodos con hijos como nodos compuestos) y dispuesta por elkjs en capas. Controles locales de profundidad (1–4), dirección, relaciones y tipos; aristas con el nombre de la relación y color por relación raíz; aviso si la vista se truncó. Clic selecciona y el inspector muestra el nodo como `RefLink` con sus aristas entrantes y salientes; doble clic lo pone como foco (cambia la URL). Sin referencia muestra las vistas declaradas y pide un foco; nunca el grafo entero.
3. **Autoría & Bloques** (`AuthorWorkspace`): servicio de descomposición y recomposición estructural sobre Markdown (edición por bloques con `@astryxdesign/richtext` Lexical o fuente Markdown) y Clojure (`ns`, `defn`, `def`, docstrings), más declaración atómica de `(type-of (at ...) Tipo)` hacia `kimun/*.clj`.
4. **Tipos, Plugins & Recetas** (`CatalogWorkspace`): validación de tipos universales (`check-types`), catálogo de formas S-expression SDK + Kernel REPL con botón `"Probar en REPL"`, inventario de plugins registrados y previews in-memory de `(generated ...)` con procedencia de bloques (`Ver anclaje`).

## Navegación por referencias

Cada superficie es una vista que se abre con una referencia de `kimun.kernel.ref` (`doc:README.md`, `at:…`, un término…). La dirección es `#/<vista>/<ref codificada>`, con los paneles unidos por `|` y el panel activo en `?a=<índice>` al final (`#/ide/doc%3AREADME.md|graph/RingZeroNamespace?a=1`); atrás y adelante del navegador recorren los cambios de paneles.

- **Buscar** (`Ctrl+K` / `Cmd+K`): archivos y términos; Enter abre en el panel activo y Shift+Enter al lado.
- **Vistas**: abre IDE, Grafo, Autoría o Catálogo en el panel activo.
- **RefLink**: rótulo, origen (fuente, propio, generado) y estado de un anclaje (vigente, cambiado, roto); clic abre en su vista natural, y los botones lo abren al lado o en un modal (Esc cierra).
- Hasta 3 paneles redimensionables y cerrables; uno nuevo al lado con 3 abiertos reemplaza al activo.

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
