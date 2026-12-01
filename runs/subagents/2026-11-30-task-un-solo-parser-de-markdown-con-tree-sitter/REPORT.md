# task-un-solo-parser-de-markdown-con-tree-sitter

Cierre completado en el worktree `kimun-sem` (rama `feat/sem`) bajo la **decisión 13 (a)** del dueño (`docs/v2/drafts/decisiones-pendientes.md`: «usemos treesitter en todo lo que se pueda»).

## Cambios realizados

1. **Retiro del parser de bloques propio y unificación en tree-sitter:**
   - Eliminados `src/kimun/lib/markdown/cst.cljc` y `test/kimun/lib/markdown/cst_test.cljc`.
   - `kimun.lib.markdown.ast` y `kimun.lib.markdown.profile` usan exclusivamente la vista sobre el CST del pod (`kimun.lib.markdown.cst-ast`); se eliminaron `KIMUN_PARSER`, `*parser*`, `requested-parser`, `effective-parser` y `parse-native`.
   - Las utilidades puras sobre líneas (sin parseo) se extrajeron a `src/kimun/lib/markdown/lines.cljc`.
   - Sin pod disponible, leer Markdown falla explícitamente con `:markdown/parser-unavailable`.
   - `scripts/release.clj` actualizado para el launcher sin `KIMUN_PARSER`.
   - `test/kimun/lib/markdown/cst_ast_test.cljc` y `test/fixtures/markdown/freeform_divergences.ast.edn` actualizados al AST de tree-sitter.
   - `test/kimun/face/cli/release_test.cljc` actualizado (`jar-stale?` para reconstruir `target/kimun.jar` cuando cambian `src/` o `resources/`).
   - `test/kimun/face/cli/spec16_contract_test.cljc` actualizado para verificar el contrato de lectura `kimun.surface.markdown/treesitter` tras el retiro del parser nativo.

2. **Independencia del orden del registro de lenguajes:**
   - `kimun.kernel.trees.language` acepta `:reads-unaccepted true` (a lo sumo un lenguaje en `check-all`; dos lanzan `:trees/bad-language`).
   - `kimun.kernel.anchoring.declared/translate` consulta el lenguaje con `:reads-unaccepted` cuando ninguno acepta la ruta o el aceptante no ubica el localizador.
   - `kimun.lib.languages` marca Markdown con `:reads-unaccepted true`; verificado en `test/kimun/kernel/trees/language_test.cljc` y `test/kimun/kernel/anchoring/declared_test.cljc`.

3. **Documentación actualizada:**
   - `README.md`, `docs/v2/04-superficie-markdown.md`, `docs/v2/08-distribucion.md`, `docs/v2/10-escala.md`, `docs/v2/12-ecosistema-y-pendientes.md`, `docs/v2/14-juego-del-lenguaje.md`.

## Diferencias de AST bajo decisión 13 (a)

De todos los archivos Markdown del repositorio y fixtures (`ast-before-vs-after-files.txt`), solo cambian los 2 archivos esperados donde tree-sitter empareja vallas de código distinto al parser propio retirado (`unrepresentable-cases.txt`):
1. `runs/research/2026-11-16/sldb-features/01-capa-de-texto.md` (15 bloques dentro de un nodo `fenced_code_block` cerrado distinto por el pod).
2. `test/fixtures/markdown/freeform_divergences.md` (9 bloques dentro de un nodo `fenced_code_block`).

## Validaciones (todas en verde)

- `bb test` (incluye `bb lint`, guardado en `bb-test.txt`): `{:test 1296, :pass 12618, :fail 0, :error 0, :namespaces 166}` (exit 0).
- `bb oracle`: 11 rows, 0 mismatches (exit 0).
- `bin/kimun include check`: `ok: true`, 0 findings (exit 0).
- `bin/kimun declare anchors`: sha256 `d7fd0041175e92c9b76c509a9be4b0f1f5a70b147d0bb8023044e170c51b2ed2`, idéntico byte a byte a `declare-anchors-before.txt`.
- `(anchors)` vía `bin/kimun repl`: `ok: true`, 5/5 anclas `:resolved` (0 rotas).
- Verificación de ausencia del parser nativo: `src/kimun/lib/markdown/cst.cljc` no existe y `grep -rnE 'lib[.]markdown[.]cst([^-]|$)|KIMUN_PARSER' src test` sin coincidencias.
- `prototypes/kimun-web`:
  - `python3 -m pytest bridge/tests`: 20 passed.
  - `npx vitest run` (`web-vitest.txt`): 22 files, 168 passed.
  - `npm run build` (`web-build.txt`): exit 0.
  - `npx playwright test` (`web-playwright.txt`): 13 passed (exit 0).
