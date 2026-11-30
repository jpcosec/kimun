## REFORMULACION

**Propósito:** dejar un solo camino de lectura de Markdown —el pod tree-sitter (`kimun.lib.markdown.cst-ast`)— borrando el parser de bloques propio y el selector `KIMUN_PARSER`, y quitar la dependencia del orden del registro de lenguajes al ubicar localizadores no aceptados.
**Resultado:** (A) borrar `cst.cljc`/`cst_test.cljc`, `profile/parse` y `parse-native/*parser*/requested/effective-parser`; `ast/parse` usa siempre `cst-ast`; recablear los usos de `cst`; utilidades puras sobre texto a `kimun.lib.markdown.lines`. (B) Sin pod: `:markdown/parser-unavailable` con ruta y cómo apuntar `KIMUN_POD`, sin respaldo nativo. (C) `cst-ast` iguala el AST neutral y rehace desde el CST los bloques que enumera el dueño. (D) `:reads-unaccepted` en `kimun.kernel.trees.language` y en `anchoring.declared/translate`, a lo sumo uno por registro (`:trees/bad-language`). (E) Docs con `KIMUN_PARSER` al día.
**Repo:** `/home/jp/proyectos/kimun`.
**Límites:** no tocar inlines, pod Rust, ni salida de anchors/AST/render de otros lenguajes; divergencia de AST fuera de los dos documentos detiene la tarea. Worktree vía `deskops dispatch start executor`.

## AMBIGUEDADES

1. «Ejecutar las pruebas cambiadas junto con unos veinte namespaces más antes de reportar» — no nombra cuáles; obligaría a inventar la selección.
2. «las reglas del perfil que cst-ast aplica después del parse se quedan en profile» — no separa qué partes de `profile/parse` son reglas y cuáles parseo; obligaría a decidir el corte.
3. «si es una utilidad pura sobre texto que no es parsear» — el límite parseo/utilidad queda al juicio (ACL.2 fija `lines`, no el criterio).
4. «todos los *.md bajo git del repo mas los fixtures de test/» — profundidad y alcance de «fixtures de test/» sin acotar; obligaría a fijar el conjunto.

## DRY-RUN

**Lecturas:** `cst.cljc`, `profile`, `ast`, `cst-ast`, `blocks`, `inline`, `render`, `ast-compact`, `declare.authoring/reading`, `kernel.ports.treesitter`, `kernel.anchoring.declared`, `kernel.trees.language`, `kimun.lib.languages`, `capture.clj`, `unrepresentable-cases.txt`, `freeform_divergences.md`.
**Cambios (orden):** (1) igualar `cst-ast`; (2) `:reads-unaccepted`; (3) borrar nativo y recablear; (4) recapturar y comparar.
**Dependencias:** binario del pod (`KIMUN_POD`), `memcap`, `flock /tmp/kimun-bb.lock`, `bb`, Playwright en `prototypes/kimun-web`.
**Validaciones futuras:** `bb test`, `bb oracle`, `bin/kimun include check`, `declare anchors` byte a byte, suite web, y el `test ! -e`/`grep` de cierre.

## FUTURO

- `deskops dispatch start executor` crea worktree y rama.
- El coordinador escribe `REPORT.md` y actualiza `decisiones-pendientes.md`.
- Un humano/dueño decide si aparece divergencia fuera de los dos documentos permitidos.
- El pod (Rust) y los otros lenguajes quedan fuera de este nodo.
