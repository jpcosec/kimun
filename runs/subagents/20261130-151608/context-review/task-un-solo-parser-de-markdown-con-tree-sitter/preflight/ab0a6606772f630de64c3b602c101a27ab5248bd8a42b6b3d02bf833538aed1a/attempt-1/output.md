## REFORMULACION

**Propósito.** Eliminar el parser de bloques Markdown propio y leer Markdown solo con el pod tree-sitter (`kimun.lib.markdown.cst-ast`), y quitar del kernel la dependencia del orden del registro de lenguajes al anclar un localizador no aceptado por ningún lenguaje.

**Resultado.** No existe `src/kimun/lib/markdown/cst.cljc` ni camino nativo; sin pod se lanza `:markdown/parser-unavailable`; `bin/kimun declare anchors` y `(anchors)` idénticos byte a byte a antes; AST neutral de cada `*.md` igual al nativo previo; `bb test`, `bb oracle`, `bin/kimun include check` y pruebas web verdes; evidencia en `runs/subagents/2026-11-30-task-un-solo-parser-markdown/`.

**Repo.** Worktree nuevo `/home/jp/proyectos/kimun-markdown`, rama `refactor/one-markdown-parser` desde `main`.

**Límites.** Fuera: parser de inlines, pod (Rust), salida de anchors/AST/render, lecturas de otros lenguajes; `decisiones-pendientes.md` lo actualiza el coordinador.

## AMBIGUEDADES

1. «se mueve a un namespace de utilidades de kimun.lib.markdown con nombre propio y docstring» — no fija el nombre; obliga a inventarlo.
2. «se arregla cst-ast hasta que coincidan» — no dice dónde vive cst-ast ni si editarlo entra en alcance (el pod es Rust y está fuera); obliga a inventar ubicación y forma.
3. «unos veinte namespaces más» — no los enumera; obliga a elegir cuáles.
4. «el ancla queda :inner/:unsupported» — notación ambigua (¿dos keywords alternativos?, ¿campo de razón?); obliga a inventar representación.
5. «docs/v2/04 o el documento que describa KIMUN_PARSER» — no fija cuál; obliga a elegir.
6. «de cada *.md del repo» — no acota recorrido (¿todo el árbol, incluidos `runs/` y `pods/`?); obliga a inventar el conjunto.
7. «solo se ajusta si requería cst» — condición al juicio del ejecutor.

## DRY-RUN

Lecturas: este TaskDoc, AGENTS.md, `src/kimun/lib/markdown/{cst,cst_ast,profile,ast,blocks,inline}.cljc`, `kernel/ports/treesitter`, `kernel/anchoring/declared`, `kimun.lib.languages`, pruebas de `test/kimun/lib/markdown/`. Cambios previstos: crear worktree/rama; guardar baseline (anchors, `(anchors)`, AST nativo vs pod por cada `*.md`, sha256 y lista de diferencias); (1) igualar cst-ast; (2) deuda de orden de lenguajes; (3) borrar camino nativo y recablear usos; (4) recomparar. Dependencias: binario del pod, `bb`, `memcap`, `flock`, Playwright. Validaciones futuras: las seis del apartado Validation. Sin ejecutar nada.

## FUTURO

El coordinador escribe `REPORT.md` y actualiza `decisiones-pendientes.md`; un humano resuelve las ambigüedades 1–7; la ejecución produce el directorio de evidencia y el worktree; la disponibilidad del pod la determina el entorno.
