## REFORMULACION
Encargo ejecutable (no agregado): en el repo kimun, unificar la lectura de Markdown en el pod tree-sitter (`kimun.lib.markdown.cst-ast`), borrar el parser de bloques propio (`kimun.lib.markdown.cst`, `profile/parse`, ramas nativas de `ast` y `KIMUN_PARSER`), recablear consumidores y conservar `kimun.lib.markdown.inline`. Además, eliminar la dependencia del orden del registro de lenguajes mediante `:reads-unaccepted` en `kimun.kernel.trees.language` y `anchoring.declared/translate`. Resultado: Markdown solo con pod, error `:markdown/parser-unavailable` sin pod, AST equivalente al nativo y `declare anchors`/`(anchors)` idénticos byte a byte. Límites: fuera el parser de inlines, el pod Rust, cambios de salida/AST/render y otros lenguajes; docs solo nota fechada.

## AMBIGUEDADES
1. Evidencia: «runs/subagents/2026-11-30-task-un-solo-parser-markdown/» frente a «runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/». Obliga a inventar cuál es la ruta válida.
2. Worktree: «con su rama (a mano: uno nuevo desde main)» frente a «no se crea otro a mano». Obliga a inventar si el ejecutor crea worktree manualmente o solo usa el de dispatch.
3. Corpus de equivalencia: «el AST de cada *.md del repo es el de antes» frente a «en todo el corpus de pruebas y fixtures existentes». Obliga a inventar el alcance exacto (repo completo o solo pruebas/fixtures).
4. Respaldo: «si hay varios, el primero en el orden del registro» frente a «a lo sumo en uno (dos -> :trees/bad-language)». Obliga a inventar un caso que el propio invariante prohíbe.
5. Pruebas: «unos veinte namespaces más» no fija cantidad ni selección. Obliga a inventar qué namespaces ejecutar.

## DRY-RUN
Lecturas: TaskDoc, AGENTS.md, namespaces citados (`markdown/{cst,profile,ast,blocks,inline,render}`, `analysis.ast-compact`, `declare/{authoring,reading}`, `kernel/ports/treesitter`, `kernel/trees/language`, `kernel/anchoring/declared`, `lib/languages`), pruebas de `test/kimun/lib/markdown/`, `grep -rl KIMUN_PARSER docs/` y disponibilidad del pod. Antes de tocar: capturar `declare anchors`, `(anchors)` y AST neutral con nativo y pod para cada `*.md`, con sha256 y lista de diferencias. Cambios previstos, en orden: (1) igualar `cst-ast`; (2) implementar `:reads-unaccepted` y validación `check-all`; (3) borrar camino nativo y recablear; (4) recapturar y comparar. Dependencias: worktree de dispatch, pod release, `bb`, `flock`, `memcap`, bin/kimun. Validaciones futuras: `bb test`, `bb oracle`, `include check`, anchors idénticos, suite web y ausencia de `cst`/`KIMUN_PARSER`. Si un caso no se representa, detenerse sin borrar el parser y reportarlo.

## FUTURO
`deskops dispatch start executor` crea worktree y rama; el coordinador escribe `REPORT.md`, actualiza `docs/v2/drafts/decisiones-pendientes.md` y cierra la tarea; CI construye el pod; un humano resuelve contradicciones del input antes del despacho.
