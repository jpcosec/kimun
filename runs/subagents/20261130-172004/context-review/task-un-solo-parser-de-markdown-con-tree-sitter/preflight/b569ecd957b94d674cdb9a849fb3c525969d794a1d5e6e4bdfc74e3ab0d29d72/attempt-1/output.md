REFORMULACION
Propósito: dejar un solo lector de bloques Markdown (pod tree-sitter, `kimun.lib.markdown.cst-ast`), borrar el parser propio (`cst`, `profile/parse`, `KIMUN_PARSER`, ramas nativas de `ast`) y quitar la dependencia del orden del registro de lenguajes mediante `:reads-unaccepted`. Resultado: Markdown solo con pod (sin pod: `:markdown/parser-unavailable` con ruta y `KIMUN_POD`); AST igual al de tree-sitter salvo los dos casos de vallas listados, que se documentan; `declare anchors` y `(anchors)` idénticos byte a byte; suite e invariantes verdes; evidencia guardada. Repo: kimun; worktree y rama los crea `deskops dispatch start executor` desde main. Límites: no tocar parser de inlines, pod Rust, salida de anchors/AST/render ni otros lenguajes.

AMBIGUEDADES
1. Evidencia: «runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/» (Implementation Path) frente a «runs/subagents/2026-11-30-task-un-solo-parser-markdown/» (Done When). Forzaría elegir uno.
2. Done When: «el AST de cada *.md del repo es el de antes» frente a «el AST de referencia pasa a ser el que da tree-sitter» y «esos documentos cambian de AST». Forzaría decidir si «el de antes» admite los dos cambios.
3. Paso (4): «el AST de cada *.md igual al nativo guardado» frente a la Decisión, que cambia dos documentos. Forzaría saber qué comparación manda.
4. «Worktree: el que crea … con su rama .»: falta el nombre de rama. Forzaría inventarlo.
5. «unos veinte namespaces más»: no se enumeran. Forzaría elegir cuáles.
6. «comprobado en check-all» y «(anchors)»: no se definen. Forzaría localizarlos o inferir su criterio.

DRY-RUN (sin ejecutar)
Lecturas: TaskDoc, AGENTS.md, `unrepresentable-cases.txt`, `capture.clj`, `ast-before.sha256`, `anchors-before.sha256`, grep `KIMUN_PARSER` en `docs/`, namespaces citados, tests y fixtures. Cambios: borrar `cst.cljc` y `cst_test.cljc`; quitar parse nativo, `*parser*`, requested/effective-parser y `KIMUN_PARSER` de `ast`; recablear usos a `cst-ast`; crear `kimun.lib.markdown.lines`; añadir `:reads-unaccepted` en language/anchoring y en Markdown; igualar `cst-ast`; ajustar `freeform_divergences.md` y sus pruebas; actualizar docs y README. Dependencias: worktree deskops, pod (`bb pod`), memcap/flock, `capture.clj`, corpus git+fixtures. Validaciones futuras: `bb test`, `bb oracle`, include check, declare anchors byte a byte, pytest/vitest/build/playwright, grep de ausencia, comparación de AST y sha256.

FUTURO
El coordinador escribe REPORT.md y actualiza `decisiones-pendientes.md`; deskops crea worktree/rama; el pod se construye; un humano decide si aparece una diferencia de AST fuera de los dos casos (la tarea se detiene).
