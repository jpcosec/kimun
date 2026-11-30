## REFORMULACION
**Propósito:** eliminar los cruces de dependencias entre módulos del kernel descritos en `docs/v2/drafts/diseno-kernel-en-modulos.md §1` para que el renombrado posterior sea mecánico. **Resultado:** ocho cortes aplicados en el worktree `/home/jp/proyectos/kimun-kernel`, rama `feat/kernel-modulos`, sin mover ni renombrar archivos y sin cambiar comportamiento salvo la excepción única de `seen.edn`. **Límites:** fuera de alcance `kimun.legacy` y los nombres de CLI/MCP. Evidencia en `runs/subagents/2026-11-30-task-cortar-los-cruces-de-modulo-antes-de-mover/`.

## AMBIGUEDADES
1. «capture lo reexporta **si hace falta**»: no fija criterio; obligaría a inventar cuándo reexportar o actualizar llamadores.
2. «bb oracle (0 mismatches)»: no define qué es `oracle` ni desde qué directorio se invoca; obligaría a inventar comando y ruta.
3. «bin/kimun include check **limpio**»: no operacionaliza salida o código de éxito; obligaría a inventar el criterio de “limpio”.
4. «la suite completa y **los invariantes** estan verdes»: los invariantes no se enumeran; obligaría a inventar cuáles son.
5. Evidencia en «runs/subagents/2026-11-30-…»: ruta relativa; el cwd indicado es `/home/jp/proyectos/kimun` pero el worktree es `kimun-kernel`; obligaría a inventar la base.
6. La instrucción pide «las pills ligadas, los átomos ligados», pero el TaskDoc trae `pills: []` y `atoms: []`; obligaría a inventar contenido o asumir ausencia.
7. «los rituales enrutados por el Board» no aparecen en el bundle; obligaría a inventar cuáles aplican.
8. Punto (3): «la anotacion … la agrega **la operacion** en plugins.sexpr-sdk» no nombra la operación; obligaría a inventar la función.

## DRY-RUN
**Lecturas:** `diseno-kernel-en-modulos.md §1`, `mecanismos/modulos.md`, namespaces citados (host.datalevin, kernel.db/datalog/ref, plugins.views/support/sexpr-sdk/graph-db/authoring, graph.store, surface.declared-anchors/models.capture/markdown.ast/parse-contract/store-io, host.store-cache/treesitter/seen), tests `seen_test` y `declare_anchors_test`, `test_bridge.py` y e2e. **Cambios previstos:** ocho cortes según decisiones (a), cada uno con prueba dirigida y grep vacío del require eliminado. **Dependencias:** worktree/rama, pod treesitter, `bb`, `flock`, `memcap`, pytest, node/npm/playwright. **Validaciones futuras:** las cinco del TaskDoc más greps por corte y REPORT. Sin ejecutar nada.

## FUTURO
El nodo de renombrado posterior consume el estado de cortes; un humano revisa el REPORT, interpreta `oracle`/validaciones y decide aceptación y merge.
