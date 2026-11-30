**REFORMULACION**

Nodo ejecutable (`task.refactor`), no agregado. Propósito: dejar Markdown con un solo lector, el pod tree-sitter (`kimun.lib.markdown.cst-ast`), borrando el parser propio de bloques y el selector `KIMUN_PARSER`; eliminar la dependencia del orden del registro de lenguajes para localizadores no aceptados; conservar byte a byte `declare anchors` y `(anchors)`. Repo: `kimun`. Límites: inlines propios quedan; pod (Rust) no se toca; salida de anchors/AST/render no cambia; otros lenguajes fuera; `decisiones-pendientes.md` lo actualiza el coordinador; ante imposibilidad de equivalencia se detiene sin borrar el parser propio.

**AMBIGUEDADES**

1. «el AST de cada *.md del repo es el de antes» frente a «todos los *.md bajo git del repo mas los fixtures de test/». Obliga a decidir si «Done When» incluye fixtures; las ACLARACIONES mandan, pero el criterio de cierre queda incompleto.
2. «la tarea se detiene sin borrar el parser propio» sin decir en qué punto: si ya se recablearon usos, ¿se revierte todo, se deja el estado parcial? Obliga a inventar política de parada.
3. «los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra»: el bundle no incluye rituales, pills ni átomos (listas vacías). Obliga a inventar su contenido o a asumir que no aplican.
4. «la de (anchors)»: no se define comando, formato ni fuente de esa salida. Obliga a inventar qué se captura y compara.
5. Rutas de evidencia: «runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/» frente a «task-un-solo-parser-markdown/». Obliga a elegir una.
6. «unos veinte namespaces más»: sin lista. Obliga a inventar el conjunto de pruebas previas al reporte.

**DRY-RUN**

Lecturas: TaskDoc, `src/kimun/lib/markdown/{cst,profile,ast,cst_ast}.cljc`, usos listados, `kernel/trees/language`, `kernel/anchoring/declared`, `lib/languages`, docs con `KIMUN_PARSER`, corpus `*.md` y fixtures. Cambios: igualar `cst-ast`; añadir `:reads-unaccepted` y validación `:trees/bad-language`; borrar `cst.cljc` y su test, `profile/parse`, selector y usos; mover utilidades a `markdown.lines`; nota de docs. Dependencias: pod compilado, `memcap`, `flock`, worktree de `deskops dispatch start executor`. Validaciones futuras: guardar before/after con sha256, `bb test`, `bb oracle`, `include check`, `declare anchors`, suites web y grep final.

**FUTURO**

Coordinador: escribe `REPORT.md` y actualiza `decisiones-pendientes.md`. `deskops dispatch start executor`: crea worktree y rama. Humano/coordinador: decide si un caso sin representación en el CST detiene y cómo continuar.
