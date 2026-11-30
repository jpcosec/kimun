## REFORMULACION

Encargo: refactor de kimun (repo kimun, worktree `/home/jp/proyectos/kimun-kernel2`, rama `feat/kernel-fuera`) para sacar del kernel lo específico de lenguaje. Resultado: `kimun.kernel.trees` queda con solo el contrato genérico de lenguaje; `kimun.kernel.anchoring` despacha por `:accepts?` y recibe `:languages`; Markdown y Clojure se mueven a `kimun.lib.*` y se registran desde `kimun.lib.languages/default`, sin cambiar salidas de `declare anchors`, `Sosten`, CLI, MCP, HTTP ni bridge. Límites: no unificar los dos caminos de Markdown, no añadir lenguajes, no tocar `kimun.legacy` salvo requires. Depende de `task-sacar-del-kernel-lo-que-no-es-kernel`. Validación: `bb test`, `bb oracle`, `bin/kimun include check`, `bin/kimun declare anchors`, y suite web (pytest, vitest, build, playwright).

## AMBIGUEDADES

1. «el error declare/bad-locator existente»: no se cita namespace ni forma del error; obligaría a inventar su identificador exacto.
2. «la huella como hoy»: no se especifica algoritmo ni forma del `:hash`; obligaría a inventar el contrato de huella.
3. «el resultado de estado que hoy da mark-states»: falta la forma exacta; obligaría a inventar claves y reasons.
4. «y los que aparezcan»: lista abierta de llamadores de `declared`; obligaría a inventar el conjunto final.
5. «con sus externas» (check_rings): no enumera las dependencias externas permitidas por prefijo; obligaría a inventarlas.
6. «las ops del SDK»: no nombra cuáles se comparan byte a byte; obligaría a inventar el conjunto de comparación.
7. «un cruce que las reglas prohiben»: no define qué cruce ni qué regla; obligaría a inventar el criterio.

## DRY-RUN

Lecturas: TaskDoc, `mecanismos/modulos.md`, config de `check_rings`, namespaces citados (`kernel.trees.*`, `kernel.anchoring.*`, `lib.declare`, `lib.typing`, `ops.sdk`, `ops.plugins`, `face.cli`), tests espejo, docs de §1 y §3 y AGENTS/README. Cambios previstos: crear `kernel.trees.language`; ampliar `anchoring.declared` con `:languages`; `git mv` de ocho namespaces Markdown, `clojure-anchors`, `ast-compact` y la parte Markdown de `anchoring.marks`; añadir `kimun.lib.languages`; actualizar llamadores, `check_rings`, docs y anclas. Dependencias: integración previa de la tarea antecesora, rama rebasada sobre main y pod tree-sitter. Validaciones futuras: los cinco comandos listados, más verificación de no requires kernel↔lib.

## FUTURO

Otro nodo/ejecutor realizará los movimientos y correrá las validaciones; el coordinador redacta `REPORT.md`; un humano decide integración de rama y aceptación de resultados.
