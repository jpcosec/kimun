# `kimun.face.cli.commands.doctor` sin tests directos

Corte del 2026-12-14. Namespace en «Uncovered namespaces» de `bb coverage` (el `doctor` solo se
probaba por la CLI y por `kimun.ops.doctor`).

## Hecho

- `test/kimun/face/cli/commands/doctor_test.cljc` (nuevo, 4 tests, 20 aserciones; `doctor/diagnose`
  sustituido con `with-redefs`): subcomando `nope` y posicionales ⇒ `:cli/usage`; `nil`/`run`/
  `check` aceptados; un `error` ⇒ `:doctor/failed` exit 3 con el informe en `:error :data`;
  `:strict` falla con `repairable > 0` y sin `:strict` no; `--only` no es strictness; `cwd` y
  `{:only :compact}` llegan a `diagnose`, sin `cwd` usa `.`; la respuesta es el informe.

## Validación

- `bb test kimun.face.cli.commands.doctor-test` → 4 tests, 20 assertions, 0 failures, 0 errors.
- `bb test doctor` → 2 namespaces, 16 tests, 77 assertions, 0 failures, 0 errors.
- `bb coverage`: `face` 16/30 → **17/30** (56.7%), `direct=15`; `kimun.face.cli.commands.doctor`
  ya no sale en «Uncovered namespaces».
- `bb lint` → 166 files ok, versions ok.
