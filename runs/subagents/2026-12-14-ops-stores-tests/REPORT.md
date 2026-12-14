# `kimun.ops.stores` sin tests directos

Corte del 2026-12-14. Tercer namespace de `ops` sin cubrir en `bb coverage` (el puntero
`.kimun/seen.edn` solo se probaba a través de la CLI).

## Hecho

- `test/kimun/ops/stores_test.cljc` (nuevo, 6 tests, 28 aserciones) sobre un repo git temporal:
  - `seen-dir`: `--store` es el directorio mismo, `$KIMUN_STORE` también, si no `<root>/.kimun`;
  - `pointer`/`set-pointer!`: sin puntero solo `:head`; `set-pointer!` nil fija HEAD y reporta
    `:previous`; un commit nuevo deja el puntero `:behind true`; moviéndolo se pone al día y
    volver atrás lo deja otra vez `:behind`;
  - `changed-data`: sin puntero ni `--since` ⇒ `:cli/usage`; con puntero devuelve `:since` (el
    puntero), `:head` y `:files` con sus `:anchors`; `--since HEAD` gana al puntero;
  - `safe-git-changed`: `nil` fuera de git, mapa dentro;
  - `eval-ro`: evalúa `(+ 1 2)` y `(about "svc.web")` sobre las declaraciones del proyecto
    (`:other` = `{:term "svc.api"}`) sin crear `.kimun/`;
  - `write-project-file!`: escribe `docs/out/n.md` creando directorios; `../escape.md`, ruta
    absoluta, `.kimun/…` y `.git/…` ⇒ `:path/forbidden`; un directorio ⇒ `:path/not-a-file`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.ops.stores-test`: Ran 6 tests containing 28 assertions, 0 failures, 0 errors.
- `bb coverage`: `150/166 namespaces covered (90.4%)`, `ops 22/23 (95.7%) direct=12` (antes
  `149/166`, `21/23 direct=11`). Queda `kimun.ops.declare` como único de `ops`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
