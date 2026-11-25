# REPORT: task-previsualizar-recetas-de-kimun (2026-11-25)

Worktree aislado: `/tmp/kimun-preview-recetas-wt`.

## Archivos modificados

- `src/kimun/surface/generate.cljc`:
  - `select-recipes`: filtra `recipes` por una colección o conjunto de rutas normalizadas (o devuelve todas en orden de `:path` si `paths` es `nil`/vacío), deduplica preservando orden determinista por `:path`, y lanza `:declare/unknown-generated` con `{:path p :declared […]}` ante cualquier ruta no declarada antes de ejecutar recetas.
  - `preview`: función pura que delega en `run` sin tocar disco; acepta `[host recipes ctx]`, `[host recipes ctx opts-or-paths]` (`{:paths … :timeout-ms …}` o colección/conjunto de rutas), y `[host recipes ctx paths opts]`.
- `src/kimun/cli/commands/declare.cljc`:
  - `generation-context` (helper compartido entre `generate-of` y `preview-of`): reúne declaraciones, recetas, errores de lectura y `ask-ctx` excluyendo todas las rutas generadas declaradas de `:paths` para mantener paridad exacta de bytes entre `generate` y `preview`.
  - `relative-to-root`: generalizada para normalizar rutas relativas al `cwd` respecto de `root` en `about` y `preview`, rechazando rutas fuera de la raíz con `:cli/usage` (exit 6).
  - `preview-of` (registrada como `"preview"` en `commands` y listada en `dispatch`): acepta `[PATH…]` opcionales, rechaza cadenas en blanco o fuera de la raíz con `:cli/usage`, selecciona recetas con `generate/select-recipes`, valida los destinos seleccionados con `check-target!` sin escribir nada en disco, ejecuta `generate/preview` y devuelve `out/ok` `"declare preview"` con `{:root :files [{:path :text :bytes :declared-at}] :summary {:files :bytes}}` (más `:reading-errors` si hay errores de lectores).
- `src/kimun/cli/main.cljc`:
  - Añadida la línea de ayuda de `declare preview [PATH…]` en `usage`.
- `src/kimun/surface/mcp.cljc`:
  - Registrada la herramienta de solo lectura `kimun_declare_preview` (`:read-only true`) con propiedad opcional `:paths` (`array` de `string`), mapeando a `["declare" "preview" ...]`.
- `test/kimun/surface/generate_test.cljc`:
  - Añadido `preview-runs-selected-recipes-and-validates-paths` (previsualización completa equivalente a `run`, filtrado por vector/conjunto/4-aridades/5-aridades, deduplicación, omisión de recetas no seleccionadas con fallo, error `:declare/unknown-generated`, propagación de `:declare/bad-recipe`, `:declare/recipe` y `:declare/timeout`).
- `test/kimun/cli/generate_test.cljc`:
  - Ampliado `usage-and-an-empty-project` y añadidos `preview-matches-generate-bytes-and-touches-nothing`, `preview-filters-paths-normalizes-from-cwd-and-rejects-bad-targets` y `preview-propagates-reading-errors` (igualdad exacta de bytes UTF-8 contra `declare generate`, con y sin git, antes y después de generar, árbol y `git status` intactos, resolución relativa desde subdirectorios, rechazo de rutas desconocidas/prohibidas/fuera de raíz, propagación de `:reading-errors`).
- `test/kimun/cli/mcp_test.cljc`:
  - Actualizada la lista y cuenta de herramientas (`11` -> `12`) para incluir `kimun_declare_preview` (`readOnlyHint: true`), casos de `argv`, validación de esquema (`-32602`), y ejecución real sobre stdio con `bin/kimun mcp` verificando `tools/list` y `tools/call` sin escritura en disco.

## Validación ejecutada

Todos los comandos se ejecutaron dentro de `/tmp/kimun-preview-recetas-wt` bajo `flock /tmp/kimun-bb.lock env KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3`:

1. `bb lint`:
   - Resultado: `rings and docstrings ok: 111 files` (exit 0).
2. `bb oracle`:
   - Resultado: `9 rows, 0 mismatches` (exit 0).
3. `bin/kimun include check`:
   - Resultado: `"ok" : true`, 0 hallazgos (exit 0).
4. Tanda dirigida `bb -e` con `kimun.test.tmp` apuntando a un directorio `mktemp -d` limpiado en `finally` (`tree-sitter pod: available`), ejecutando 28 namespaces juntos (`kimun.surface.generate-test`, `kimun.cli.generate-test`, `kimun.cli.mcp-test`, `kimun.cli.declare-test`, `kimun.cli.declare-project-test`, `kimun.cli.declare-ask-test`, `kimun.cli.declare-anchors-test`, `kimun.cli.declare-fixes-test`, `kimun.cli.declare-root-test`, `kimun.cli.reading-test`, `kimun.cli.main-test`, `kimun.cli.include-test`, `kimun.cli.changed-test`, `kimun.cli.seen-test`, `kimun.cli.sense-test`, `kimun.surface.declare-test`, `kimun.surface.declare-project-test`, `kimun.surface.declare-fixes-test`, `kimun.surface.declared-anchors-test`, `kimun.surface.propositions-test`, `kimun.surface.reading-test`, `kimun.surface.include-test`, `kimun.surface.http-test`, `kimun.surface.signals-test`, `kimun.kernel.canon-test`, `kimun.kernel.anchor-test`, `kimun.kernel.node-test`, `kimun.kernel.plan-test`):
   - `kimun.surface.generate-test`: 13 tests, 89 assertions, 0 failures, 0 errors.
   - `kimun.cli.generate-test`: 12 tests, 157 assertions, 0 failures, 0 errors.
   - `kimun.cli.mcp-test`: 6 tests, 218 assertions, 0 failures, 0 errors.
   - Total de los 28 namespaces: `TOTALS: {:test 214, :pass 1537, :fail 0, :error 0, :namespaces 28}` (exit 0).

## Notas y límites

- `select-recipes` utiliza `(sort (set paths))` para deduplicar cualquier colección o conjunto (incluidos `PersistentHashSet`, donde `distinct` en Babashka/Clojure falla al desestructurar con `nth`) y mantiene el orden canónico por `:path`.
- En `preview-of`, `check-target!` valida únicamente las recetas seleccionadas (permitiendo previsualizar un subconjunto sano aunque otra receta no pedida tenga destino prohibido o lance error), mientras que `generation-context` excluye siempre del universo de `:members` todas las rutas declaradas con `generated`.
- No se ejecutó la suite completa (`bb test`) desde este worktree, según la regla de trabajo paralelo; queda cubierta la tanda dirigida de 28 namespaces con el pod tree-sitter cargado.
