# `kimun.face.cli.commands.pkg` sin tests directos

Corte del 2026-12-14. Namespace en «Uncovered namespaces» de `bb coverage`: el grupo `pkg` solo
se probaba por la CLI (`kimun.face.cli.pkg-test`) y `ops.pkg`.

## Hecho

- `test/kimun/face/cli/commands/pkg_test.cljc` (nuevo, 6 tests, 36 aserciones; `ops.pkg`
  sustituido con `with-redefs`): `dispatch` desconocido/ausente (`cli/usage`, exit 6, `:known`
  `check init list new`); `--ring 5`/`abc` ⇒ `:cli/usage` en `check`/`list`; `check` pasa
  `[cwd ring lean?]` y mapea `ok` o `:pkg/check-failed` (exit 1, `findings` en `:error :data`);
  `list` rechaza argumentos y responde `{:count :ring-filter :by-ring :by-origin :order
  :packages}` o el fallo; `new` exige `--ring` y un id, mapea sus siete opciones a `create-package!`;
  `init` exige un nombre y mapea `kind` (default `:clj`), `lean?` (`--no-lean` ⇒ false),
  `dir`, `force?`.

## Validación

- `bb test kimun.face.cli.commands.pkg-test` → 6 tests, 36 assertions, 0 failures, 0 errors.
- `bb test kimun.face.cli.pkg-test kimun.face.cli.commands.pkg-test` → 2 namespaces, 11 tests,
  75 assertions, 0 failures, 0 errors.
- `bb coverage`: `face` 21/30 → **24/30** (80.0%), `direct=22`; `kimun.face.cli.commands.pkg`
  ya no sale en «Uncovered namespaces».
- `bb lint` → 166 files ok, versions ok.
