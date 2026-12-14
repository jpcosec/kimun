# `kimun.face.cli.commands.pkg` sin tests directos

Corte del 2026-12-14, ya en `main` (el worktree del merge se consolidó y la rama entró en main).
Tercer namespace de `face.cli.commands` con test directo; los anteriores se hicieron en paralelo
(`include`, `vocab`, `doctor`, `sparql`, `fields`).

## Hecho

- `test/kimun/face/cli/commands/pkg_test.cljc` (nuevo, 4 tests, 32 aserciones), llamando a los
  handlers del namespace sin pasar por `main/run`:
  - `dispatch`: subcomando desconocido ⇒ envelope exit 6 con `:known ["check" "init" "list" "new"]`
    y `unknown subcommand `pkg nope``; sin subcomando ⇒ `missing subcommand`;
  - `check` en este repo: envelope `pkg check` ok, `:checked` > 0, `:findings` vacío; `list`
    `--ring 1`: `pkg list` con `:ring-filter 1`, `:count` > 0 y `:order` vector;
    `--ring 0` ⇒ `:cli/usage` (se lanza); `list` con argumentos ⇒ `:cli/usage`;
  - `check` sobre un proyecto con una violación de anillo: envelope `:pkg/check-failed` exit 1
    con un finding `:pkg/ring-violation`;
  - `new`: `--ring` y un solo `<ns>/<name>` obligatorios (`:cli/usage` en los tres casos) y
    scaffold real bajo `--dir`; `init`: nombre obligatorio, uno solo, y scaffold con
    `--no-lean`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.face.cli.commands.pkg-test`: Ran 4 tests containing 32 assertions, 0 failures,
  0 errors.
- `bb coverage`: `157/166 namespaces covered (94.6%)`, `face 21/30 (70.0%) direct=19`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
