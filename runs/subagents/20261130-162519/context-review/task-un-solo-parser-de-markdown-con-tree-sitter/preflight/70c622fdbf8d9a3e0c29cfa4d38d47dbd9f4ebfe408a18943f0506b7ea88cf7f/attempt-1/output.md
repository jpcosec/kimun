## REFORMULACION

Encargo: en el repo kimun, sobre el worktree/rama que crea `deskops dispatch start executor` desde main, unificar la lectura de Markdown en el pod tree-sitter (`kimun.lib.markdown.cst-ast`), borrar el parser de bloques propio (`kimun.lib.markdown.cst`, `profile/parse`, selección `KIMUN_PARSER` en `ast`), recablear sus consumidores y, sin pod (`available?` falso), devolver `:markdown/parser-unavailable` con ruta y cómo apuntar `KIMUN_POD`. Además, quitar la dependencia del orden del registro: `:reads-unaccepted true` opcional en `kimun.kernel.trees.language`, máximo uno (`check-all`, dos → `:trees/bad-language`), usado por `anchoring.declared/translate` cuando ningún lenguaje acepta la ruta o el que la acepta no ubica el localizador; Markdown lo lleva en `kimun.lib.languages`. Resultado: AST neutral igual al nativo, `declare anchors` y `(anchors)` idénticos byte a byte, suite/invariantes verdes, evidencia guardada. Límites: no tocar inlines, pod Rust, salida de anchors/AST/render ni otros lenguajes; utilidades puras de texto a `kimun.lib.markdown.lines`; los docs v2 se actualizan salvo `decisiones-pendientes.md`.

## AMBIGUEDADES

1. "runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/" frente a "runs/subagents/2026-11-30-task-un-solo-parser-markdown/": obliga a inventar la ruta canónica de evidencia.
2. "la de (anchors)": no define qué comando/salida es; obliga a inventarlo.
3. "el AST de cada *.md del repo es el de antes" frente a "docs/v2/04 ... con nota fechada; README.md": editar docs cambia su AST; hay que inventar la excepción.
4. "todos los *.md bajo git del repo": no aclara si solo tracked ni si incluye docs/runs/el propio task.
5. "bb oracle (0 diferencias)": no define el oracle; inventar qué ejecuta y compara.
6. ":markdown/parser-unavailable con la ruta buscada y cómo apuntar KIMUN_POD": no fija si es throw/retorno ni el texto exacto.
7. "se detiene sin borrar el parser propio y lo reporta con el caso": no dice cómo señalizar el alto.
8. "comprobado en check-all": no define `check-all`.
9. "las reglas del perfil que cst-ast aplica después del parse se quedan en profile": frontera no delimitada; inventar qué se borra de `profile`.

## DRY-RUN

Lecturas: TaskDoc, `markdown/{cst,profile,ast,cst_ast,inline,blocks}.cljc`, `analysis/ast-compact`, `declare/{authoring,reading}`, `kernel/ports/treesitter`, `kernel/trees/language`, `kernel/anchoring/declared`, `lib/languages`, tests y fixtures, docs con `grep KIMUN_PARSER`. Baseline (sin borrar nada): `declare anchors`, `(anchors)` y `ast/parse` nativo vs pod de cada `*.md`, con sha256 y lista de diferencias. Cambios: (1) igualar cst-ast; (2) `:reads-unaccepted` y translate; (3) borrar cst/parse nativo/selección y recablear; (4) recapturar y comparar. Dependencias: pod compilado, `KIMUN_POD`, `flock`, `memcap`, worktree existente. Validaciones futuras: `bb test`, `bb oracle`, `include check`, anchors byte a byte, grep de ausencia, pytest/vitest/build/playwright. Sin ejecutar nada.

## FUTURO

El coordinador escribe `REPORT.md` y actualiza `decisiones-pendientes.md`; `deskops dispatch start executor` crea worktree y rama; un humano decide si un caso no representable detiene la tarea; CI ejecuta `bb pod`.
