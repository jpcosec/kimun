REFORMULACION
El encargo es refactorizar el repo `kimun` (`/home/jp/proyectos/kimun`) para que Markdown se lea solo con el pod tree-sitter (`cst-ast`), borrar el parser de bloques nativo y la selección por `KIMUN_PARSER`, eliminar la dependencia del orden del registro de lenguajes para localizadores no aceptados, y conservar idénticos byte a byte `declare anchors`, `(anchors)` y el AST neutral de cada `*.md`. Límites: no tocar el parser de inlines, el pod Rust, la salida de anchors/AST/render ni lecturas de otros lenguajes; docs solo sobre `KIMUN_PARSER`/parser nativo; evidencia en `runs/subagents/2026-11-30-task-un-solo-parser-markdown/`.

AMBIGUEDADES
1. «se arregla cst-ast hasta que coincidan»: no define tolerancia ni qué hacer si el CST del pod no representa un caso; obliga a inventar reglas de equivalencia.
2. «si es una utilidad pura sobre texto que no es parsear (por ejemplo partir líneas conservando \r), se mueve a un namespace de utilidades de kimun.lib.markdown con nombre propio»: no da nombre ni inventario; obliga a inventar namespace y API.
3. «docs/v2/04 o el documento que describa KIMUN_PARSER»: no identifica el archivo; obliga a inventar cuál editar.
4. «unos veinte namespaces más»: no dice cuáles; obliga a inventar la selección.
5. «cuando la ruta no la acepta ningún lenguaje o el lenguaje que la acepta no ubica el localizador, prueba solo el lenguaje con :reads-unaccepted»: no aclara precedencia si un lenguaje aceptante no ubica y existe otro con la clave; obliga a inventar el orden.
6. Evidencia en «runs/subagents/2026-11-30-task-un-solo-parser-markdown/» frente al id `...con-tree-sitter`: la ruta no coincide; obliga a decidir cuál crear.

DRY-RUN
Lecturas: TaskDoc, `AGENTS.md`, namespaces citados, pruebas y docs; baseline de `bin/kimun declare anchors`, `(anchors)` y AST nativo/pod con sha256. Cambios previstos: igualar `cst-ast`; añadir `:reads-unaccepted` y su validación; recablear consumidores; borrar `cst.cljc`, `cst_test.cljc`, parse nativo y selección; mover utilidades; actualizar pruebas y docs. Dependencias: pod compilado/disponible, `KIMUN_POD`, `flock`/`memcap`, worktree desde main. Validaciones futuras: `bb test`, `bb oracle`, include check, anchors byte-idénticos, suite web/Playwright y grep de ausencia. Sin ejecutar.

FUTURO
El ejecutor produce cambios y evidencia before/after; el coordinador escribe `REPORT.md` y actualiza `decisiones-pendientes.md`; CI/humano valida el pod y decide discrepancias de paridad no cubiertas.
