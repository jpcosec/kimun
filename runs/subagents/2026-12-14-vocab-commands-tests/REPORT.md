# `kimun.face.cli.commands.vocab` sin tests directos (y el mismatch pendiente, cerrado)

Corte del 2026-12-14. Segundo namespace de `face.cli.commands` con test directo; de paso queda
verificado el camino `:vocab/roundtrip-mismatch` que la nota de `ops.vocab` dejó como caso abierto.

## Hecho

- `test/kimun/face/cli/vocab_commands_test.cljc` (nuevo, 2 tests, 27 aserciones):
  - `dispatch`: subcomando desconocido ⇒ envelope exit 6 con `:known ["check" "compile"]` y
    mensaje `unknown subcommand `vocab nope``; sin subcomando ⇒ `missing subcommand`; `compile`
    sobre una fuente ausente deja pasar el `:vocab/missing` de `ops.vocab` (se lanza);
  - con adapter (se salta si falta): `compile` contesta su envelope `vocab compile` con `ns` y
    `out`; `check` de un compilado fresco y de vuelta fiel ⇒ `vocab check` con `:checked 1`,
    `stale 0`, `mismatches 0`; **un `.clj` compilado con la etiqueta cambiada** (`"Mini"` →
    `"Mini inventada"`) ⇒ `:vocab/roundtrip-mismatch` exit 3 con `:mismatches ["mini"]`; tocar
    la fuente `.ttl` tras compilar ⇒ `:vocab/stale` exit 2 con `:stale ["mini"]`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.face.cli.vocab-commands-test`: Ran 2 tests containing 27 assertions, 0 failures,
  0 errors (con el venv del adapter enlazado read-only; enlace retirado después).
- `bb coverage`: `153/166 namespaces covered (92.2%)` (antes `152/166`); `face 17/30 (56.7%)`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
