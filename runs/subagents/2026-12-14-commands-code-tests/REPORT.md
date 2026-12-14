# `kimun.face.cli.commands.code` sin tests directos

Corte del 2026-12-14 en `main`. Siguiente namespace de `face.cli.commands` sin cubrir en
`bb coverage` (`include`, `vocab`, `pkg`, `doctor`, `sparql`, `fields`, `declare`, `graph` ya
tienen el suyo).

## Hecho

- `test/kimun/face/cli/commands/code_test.cljc` (nuevo, 3 tests, 25 aserciones):
  - `dispatch` y usos: subcomando desconocido ⇒ `:cli/usage` lanzado con `:known ["catalog" "eval"]`
    y mensaje `unknown `code` command: nope`; sin subcomando ⇒ `(none)`; `catalog` con
    posicionales ⇒ `:cli/usage`; `eval` con 0 o 2 expresiones ⇒ `:cli/usage`;
    `KIMUN_CODE_MODE_TIMEOUT_MS` en `0` o `"soon"` ⇒ `:cli/usage`;
  - `catalog`: envelope `code catalog` con las funciones del SDK read-only (`sdk/read` y
    compañía, con firma y doc);
  - `eval`: en el worker aislado, `(+ 1 2)` ⇒ envelope `code eval` con `:result 3` y
    `:ns "kimun.code"`; `(slurp "/etc/hostname")` no existe en el worker ⇒ envelope
    `:code-mode/eval` exit 3; `(loop [] (recur))` con `KIMUN_CODE_MODE_TIMEOUT_MS=300` ⇒
    `:code-mode/timeout` exit 3 con `:timeout-ms 300`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.face.cli.commands.code-test`: Ran 3 tests containing 25 assertions, 0 failures,
  0 errors.
- `bb coverage`: `160/166 namespaces covered (96.4%)`, `face 24/30 (80.0%) direct=22`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
