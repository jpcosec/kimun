# `kimun.face.cli.commands.include` sin tests directos (primero de `face.cli.*`)

Corte del 2026-12-14. Cerrado el anillo `ops`, los 15 namespaces sin cubrir son `kimun.face.cli.*`;
la cobertura no los ve porque `main` los carga con `lazy-call` (no hay require estático) y la CLI
se probaba solo por `main/run`.

## Hecho

- `test/kimun/face/cli/include_commands_test.cljc` (nuevo, 4 tests, 45 aserciones) sobre un repo
  git temporal, llamando a los handlers del namespace:
  - `check`: declarado y rastreado → envelope ok `include check` con `:findings`; documento sin
    `git add` → `:include/drift` exit 3 con `:paths` y `:findings`; `--staged` compara lo staged;
    argumento posicional ⇒ `:cli/usage` (se lanza, no se contesta);
  - `gitignore`: sin `--write` contesta el bloque y no crea `.gitignore`; con `--write` añade el
    bloque a un `.gitignore` con contenido y escribir dos veces da los mismos bytes; `.kimun/`,
    `.kimun/cache/` y `!docs/**/*.md`;
  - `hook`: `--install` escribe el hook gestionado y ejecutable; sobre un hook ajeno ejecutable
    lo encadena en `pre-commit.kimun-prev` y `--uninstall` lo restaura; `--uninstall` sin hook
    contesta `installed false`; sin bandera o con las dos ⇒ `:cli/usage`;
  - `dispatch`: enruta `check` y `gitignore`; subcomando desconocido ⇒ envelope exit 6 con
    `:known` y mensaje `unknown subcommand `include nope``; sin subcomando ⇒ `missing subcommand`.
- Sin cambios en `src/`.

## Validación (salida real)

- `bb test kimun.face.cli.include-commands-test`: Ran 4 tests containing 45 assertions, 0 failures,
  0 errors.
- `bb coverage`: `152/166 namespaces covered (91.6%)` (antes `151/166`); `face 16/30 (53.3%)`.
- `bb lint`: 166 archivos, 27 paquetes; versions ok.
