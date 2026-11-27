# T1: Anillos concéntricos estrictos y eliminación de dependencias `surface -> cli`

Se implementó el corte de anillos concéntricos estrictos (`docs/v2/drafts/arquitectura-anillos-plugins.md §1`, tarea `desk/tasks/task-definir-anillos-estrictos-y-eliminar-dependencias-hacia-cli.md`) en un worktree aislado sobre `main`, eliminando toda dependencia de código no-CLI hacia `kimun.cli.*` y endureciendo el linter estático.

## Cambios realizados

1. **Anillo 0 (`src/kimun/kernel/envelope.cljc`)**:
   - Namespace puro, sin `#?`, sin estado mutable global ni dependencias externas (`clojure.*`/`kimun.kernel.*` únicamente).
   - Aloja `type-name`, `ok`, `failure` y `exit-code` con docstrings citando `docs/v2/06 §1`.
   - `src/kimun/cli/out.cljc` delega `type-name`, `ok`, `failure` y `exit-code` a `kimun.kernel.envelope` y conserva `emit`.

2. **Anillo 3 — Errores y Store I/O (`src/kimun/surface/errors.cljc`, `src/kimun/surface/store_io.cljc`)**:
   - `kimun.surface.errors` aloja `exit-for` y `wrap` usando `kimun.kernel.envelope/failure`; `src/kimun/cli/errors.cljc` queda como fachada delegando ambos vars.
   - `kimun.surface.store-io` aloja descubrimiento, apertura, backend, `*wait*`, inicialización y enlaces (`dirname`, `descriptor-path`, `store?`, `discover`, `normalize-store-path`, `resolve-store`, `*wait*`, `backend`, `open!`, `open-for`, `store-ref`, `write-file!`, `default-name`, `init!`, `link!`, `unlink!`, `links`, `linked-stores`).
   - `src/kimun/cli/store.cljc` delega todas las funciones públicas y `dirname` a `kimun.surface.store-io` sin duplicar `*wait*`.
   - `src/kimun/cli/main.cljc` vincula `kimun.surface.store-io/*wait*` directamente en `run` e inyecta `:run run` en el grupo `"serve"`.

3. **Eliminación de dependencias `kimun.cli.*` y `requiring-resolve` fuera de `cli/`**:
   - `src/kimun/surface/http.cljc`: requiere `kimun.kernel.envelope` y `kimun.surface.errors`.
   - `src/kimun/surface/http/guard.cljc`: requiere `kimun.kernel.envelope`.
   - `src/kimun/surface/http/routes.cljc`: requiere `kimun.kernel.envelope`.
   - `src/kimun/surface/http/views.cljc`: requiere `kimun.kernel.envelope`, `kimun.kernel.err` y `kimun.surface.store-io`; eliminó `(requiring-resolve 'kimun.cli.main/run)` en `run-command`, exigiendo `(:run ctx)` y lanzando `:serve/no-runner` (HTTP 500) cuando falta.
   - `src/kimun/cli/commands/serve.cljc`: pasa `:run (:run ctx)` hacia `http/start!`.
   - `src/kimun/surface/mcp.cljc`: requiere `kimun.kernel.envelope` en lugar de `kimun.cli.out`; serializa el envelope JSON con `cheshire.core/generate-string` (idéntico a `(out/emit envelope "json")`) y responde `mcp/no-runner` si falta `:run`.
   - `src/kimun/surface/index/cache.cljc`: requiere `kimun.surface.store-io` en lugar de `kimun.cli.store`.

4. **Linter estático y documentación (`scripts/check_rings.clj`, `docs/v2/03-estandares-de-codigo.md`)**:
   - `rings` actualizado con los 5 anillos explícitos (`kimun.kernel.*`, `kimun.host.*`, `kimun.surface.markdown.*`, `kimun.engine.*`, `kimun.graph.*`, `kimun.plugins.*`, `kimun.surface.*`, `kimun.cli.*`) sin catch-all `kimun.*`.
   - `graph-clients` actualizado a `#{"kimun.graph." "kimun.plugins." "kimun.cli."}`.
   - `check-file` extendido con `requiring-resolves-of` para detectar llamadas `(requiring-resolve (quote <sym>))` que crucen hacia anillos prohibidos.
   - `docs/v2/03-estandares-de-codigo.md §1` actualizado para documentar los 5 anillos concéntricos.

5. **Pruebas (`test/kimun/kernel/envelope_test.cljc`, `test/kimun/lint_test.cljc`, tests HTTP)**:
   - Nuevo `test/kimun/kernel/envelope_test.cljc` cubriendo `type-name`, `ok`, `failure`, `exit-code` y delegación desde `kimun.cli.out`.
   - Ampliado `test/kimun/lint_test.cljc` con casos negativos (`surface -> cli`, `plugins -> cli`, `engine -> plugins/surface/graph/cli`, `requiring-resolve` entre anillos) y positivos.
   - Actualizados `test/kimun/surface/http/support.cljc`, `test/kimun/surface/http_test.cljc`, `test/kimun/surface/http/security_test.cljc` y `test/kimun/surface/http/serve_safe_test.cljc` para inyectar `:run main/run`, además de verificar `:serve/no-runner` sin `:run`.

## Validación (`runs/subagents/2026-11-27-anillos-estrictos/validation.log`)

- `bb lint`: `rings and docstrings ok: 118 files` (exit 0).
- `bb oracle`: `9 rows, 0 mismatches` (exit 0).
- `./bin/kimun include check --format text`: `ok: true` (exit 0).
- `rg -n 'kimun\.cli' src/kimun/ --glob '!src/kimun/cli/**'`: 0 `require` y 0 `requiring-resolve` hacia `kimun.cli.*` (solo 6 menciones textuales preexistentes en docstrings).
- 27 namespaces dirigidos (`kimun.kernel.envelope-test`, `kimun.lint-test`, todos los `kimun.surface.http.*`, `kimun.surface.http-test`, `kimun.cli.mcp-test`, `kimun.cli.code-mode-mcp-test`, `kimun.surface.index.cache-test`, `kimun.cli.stores-test`, `kimun.cli.main-test`, `kimun.cli.graph-test`, `kimun.cli.edges-test`, `kimun.cli.find-test`, `kimun.cli.diagnostics-test`, `kimun.cli.docs-test`, `kimun.cli.routes-test`, `kimun.cli.cold-cache-test`, `kimun.doc14-contract-test`, `kimun.spec16-models-contract-test`, `kimun.wittgenstein-manifest-test`, `kimun.cli.spec16-readers-test`, `kimun.cli.generate-test`):
  `Ran 263 tests containing 4164 assertions. 0 failures, 0 errors.`
