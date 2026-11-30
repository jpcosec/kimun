## REFORMULACION
Propósito: dejar un solo camino de lectura de Markdown basado en el pod de tree-sitter. Resultado: se borra el parser de bloques propio (`cst.cljc`, `profile/parse`, `parse-native`, `KIMUN_PARSER`), `ast/parse` usa siempre `cst-ast`, el kernel deja de depender del orden del registro de lenguajes (`:reads-unaccepted`, `:trees/bad-language`), y `declare anchors`/`(anchors)` quedan idénticos byte a byte salvo los dos documentos de la decisión del dueño (2026-12-01). Repo: kimun (`src/kimun`, `test/kimun`, `prototypes/kimun-web`, `docs/v2`). Límites: no se toca el parser de inlines, el pod (Rust), ni salidas de anchors/AST/render fuera de la excepción; `docs/v2/drafts/decisiones-pendientes.md` lo actualiza el coordinador; nada de `git stash`.

## AMBIGUEDADES
1. «los dos casos de runs/.../unrepresentable-cases.txt» — el contenido del archivo no está en el bundle; habría que inventar qué documentos y bloques cambian de AST.
2. «el cambio se lista en el REPORT por archivo y bloque» frente a «REPORT.md lo escribe el coordinador» — no se sabe si el ejecutor redacta esa lista o solo la evidencia.
3. «capture.clj» — sin ruta; obligaría a inventar dónde vive y cómo se invoca.
4. «unos veinte namespaces más» — indeterminado; obligaría a elegir cuáles.
5. «listas con 1)» — redacción incompleta; obligaría a inventar el caso de bloque a rehacer.

## DRY-RUN
Nodo no ejecutable: es un TaskDoc que despacha `deskops dispatch start executor` (worktree/rama). Un ejecutor futuro: (1) guardaría evidencia before (`ast-before.sha256`, `anchors-before.sha256`, regenerando `.edn` con `capture.clj`); (2) igualaría `cst-ast`; (3) implementaría `:reads-unaccepted` en `trees.language`/`anchoring.declared`/`languages`; (4) borraría el camino nativo y recablearía usos de `cst` a `markdown.lines` o a la vista del pod; (5) compararía after. Depende del pod compilado (`bb pod`), `flock`, `memcap`, del corpus `*.md` y fixtures, y de `capture.clj`. Validaciones futuras: las seis de la sección Validation.

## FUTURO
Deciden/producen otros: el dueño (ya fijó la decisión 13), el coordinador (REPORT.md y `decisiones-pendientes.md`), `deskops dispatch` (worktree y rama) y CI (build del pod). No son ambigüedades.
