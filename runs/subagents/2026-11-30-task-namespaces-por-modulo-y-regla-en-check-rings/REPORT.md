# task-namespaces-por-modulo-y-regla-en-check-rings

Ejecutor: subagente (Sonnet) en el worktree `kimun-kernel`, rama `feat/kernel-modulos`, commit
`aba38b17`. Lo guarda el coordinador a partir del reporte final del ejecutor.

## Qué se movió

Se movieron 140 namespaces de `src/` y 157 de `test/` con `git mv`. La tabla completa está en
`namespace-map.txt`.

| Módulo | Namespaces |
|---|---|
| `kernel.base` | 4 |
| `kernel.ports` | 11 |
| `kernel.graph` | 2 |
| `kernel.query` | 5 |
| `kernel.trees` | 9 |
| `kernel.anchoring` | 2 |
| `kernel.projection` | 2 |
| `kernel.support` | 1 |
| `lib.declare` | 6 |
| `lib.session` | 2 |
| `lib.models` | 15 |
| `lib.links` | 5 |
| `lib.analysis` | 3 |
| `lib.notation` | 3 |
| `lib.typing` | 1 |
| `legacy` | 32 |
| `ops` | 2 |
| `face` | 35 |

**Nombres que el mapa no fijaba:**

- **Colisiones.**
  - `surface.markdown.anchors` → `kernel.anchoring.marks`
  - `surface.declared-anchors` → `kernel.anchoring.declared`
  - `surface.markdown.render` → `kernel.trees.render`
- **Namespaces sin hoja.**
  - `surface.links` → `lib.links.core`
  - `surface.http` → `face.http.core`
  - `plugins.support` → `kernel.support.support`
- **Legacy** conserva su estructura interna: `legacy.kernel.*`, `legacy.host.*`,
  `legacy.surface.*` y `legacy.graph.*`.

**Decisión del coordinador.** `surface.models.blocks` va a `kernel.trees.blocks`. Por eso
`anchoring.marks/aligned-spans` vuelve a recibir solo `[text]`, y ninguno de sus seis llamadores
necesita ya `models.blocks`.

## check_rings

- Hace cumplir las reglas de módulo de la tarea:
  - una lista de librerías externas por prefijo de módulo;
  - la regla de `def` mutable en todo el kernel menos `ports`;
  - la regla de reader conditionals en todo el kernel menos `ports`, `trees` y `base.err`
    (`trees` viene de surface y engine, donde se permitían).
- Se retiraron `pending-graph-crossings`, `graph-package` y `graph-clients`.
- `pending-crossings` queda con una sola entrada: `kimun.kernel.base.canon` →
  `kimun.kernel.ports.core`. `canon` hashea a través de los protocolos de Puertos, y `base` no
  puede requerir otro módulo. Queda como deuda escrita.

## Anclas

`declare anchors` dio 5 resueltas y 0 rotas antes, y lo mismo después. Se actualizaron las rutas,
los localizadores `{:ns}` y `ring-of` en `kimun/architecture.clj`.

## Desviaciones

- `lint_test` pasó de 9 a 10 deftests por las reglas nuevas, así que la suite tiene 1228 tests.
- Algunos strings con forma de prefijo viejo quedaron igual porque no son namespaces:
  - los ids de motor y parser persistidos (`"kimun.surface.docs"`, `"kimun.surface.models"`,
    etc.): cambiarlos cambia el contenido de los stores y los contratos;
  - las rutas de recursos `kimun/graph/...`;
  - el directorio de proyecto `kimun/plugins/*.clj`;
  - las fixtures «malas» de `lint_test`.
- No queda ningún `(ns kimun.{host,engine,surface,plugins,cli,graph}.…)` en `src/` ni en
  `test/`. El coordinador lo comprobó con grep y borró los directorios vacíos.
- Se pusieron al día `AGENTS.md`, `README.md`, `docs/v2/03-estandares-de-codigo.md` §1 y
  `docs/v2/principios.md`.

## Validación

La corrida del ejecutor está en `full-suite.txt` y la del coordinador en `coordinator-suite.txt`.

| Comprobación | Resultado |
|---|---|
| `bb test` (incluye lint) | 1228 tests, 0 fallas |
| `bb oracle` | 0 diferencias |
| `include check` | ok |
| bridge | 20 |
| vitest | 168 |
| build | ok |
| e2e | 13 |
