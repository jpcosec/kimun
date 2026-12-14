# `13-include` describía el store y `include build`; hoy no hay store

Corte del 2026-12-14. `docs/v2/13-include.md` decía «un repo puede ignorar su store o
versionarlo», documentaba `include build [--rebuild]` y `include status`, y usaba `:store` con
`:content :inline`. Nada de eso existe desde el 2026-12-02: `include` tiene solo `check`,
`gitignore` y `hook` (`face/cli/commands/include.cljc`), `check` compara con git y el árbol de
trabajo sin abrir store, y `:store` queda como clave legada que el formato valida pero nadie
construye.

Se reescribió: las cinco claves del formato (`:include/version`, `:models`, `:documents`,
`:force`, `:exclude`) con `:store` marcado legado, los tres comandos, y cómo lo usa este repo
(declaración vacía, bloque gestionado solo con sus marcas, `include check` limpio; `build` y
`status` remitidos al archivo de la CLI retirada).

Además `bin/kimun include gitignore --write` limpió el bloque gestionado de `.gitignore`, que
seguía re-incluyendo 14 globs de desk y el store (16 líneas fuera; `.kimun/` sigue ignorado por
la regla general de arriba) y se corrigió el comentario de `.kimun.bak-*/`, que hablaba de
`include build`.

## Validación

- `check_include_doc.py` + `diff.txt`: los 3 subcomandos del código y las 6 claves del formato
  están en el documento; `build`/`status` marcados como retirados; 0 fallos.
- `include-check.txt`: `bin/kimun include check` limpio (exit 0) tras limpiar `.gitignore`.
- `gitignore.diff`: solo se quitaron líneas del bloque gestionado.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
