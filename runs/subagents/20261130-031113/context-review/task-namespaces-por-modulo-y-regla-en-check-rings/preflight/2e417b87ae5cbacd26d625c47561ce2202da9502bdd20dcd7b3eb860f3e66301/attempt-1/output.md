## REFORMULACION

Encargo: refactor en el worktree `/home/jp/proyectos/kimun-kernel`, rama `feat/kernel-modulos`, para que cada namespace de `src/` (y `test/`) viva bajo el prefijo de su módulo según el mapa copiado de `docs/v2/drafts/diseno-kernel-en-modulos.md` §3: `kimun.kernel.{base,ports,graph,query,trees,anchoring,projection,support}`, `kimun.lib.*`, `kimun.legacy.*`, `kimun.ops.*`, `kimun.face.*`. Resultado: mover con `git mv` y renombrar namespaces, actualizar requires, `requiring-resolve`, `bb.edn`, scripts, bin, resources y strings; reescribir `scripts/check_rings.clj` con las REGLAS y un `pending-legacy-crossings` que solo puede achicarse; actualizar anclas y docs indicados. Límites: no cambiar comportamiento, comandos CLI ni herramientas MCP; no reordenar `kimun.legacy` ni borrar el store viejo; no tocar `docs/archive` ni `runs/`. Cierre: sin namespaces viejos en `src/` ni `test/`, `bb lint` aplicando reglas, suite e invariantes verdes, evidencia en `runs/subagents/2026-11-30-task-namespaces-por-modulo-y-regla-en-check-rings/`.

## AMBIGUEDADES

1. «Cada namespace de src/ vive bajo el prefijo de su modulo segun §3» y «Si un archivo no aparece en el mapa, el ejecutor lo ubica por sus requires»: obliga a inventar el criterio de clasificación y el contenido completo de §3, no incluido.
2. «kernel.ports = kernel.ports (pasa a kernel.ports.core)»: no queda claro si el módulo es `kernel.ports` con archivo `core`, o el namespace final; obliga a inventar ruta y destino.
3. «Todo modulo del kernel puede requerir kernel.base» frente a «ports no requiere otro modulo del kernel»: contradicción, pues `base` es módulo del kernel; obliga a inventar la excepción.
4. «Las librerias externas ... se permiten donde hoy se permiten en el ring de origen de cada namespace»: «ring de origen» no está definido; obliga a inventar el mapa de externas permitidas.
5. «un mapa (def pending-crossings) namespace -> conjunto de requires»: no se especifica formato del conjunto ni granularidad; obliga a inventar la representación compatible con `pending-graph-crossings`.
6. «las e2e van sin flock»: no se enumera cuáles validaciones son e2e; obliga a inventar la clasificación.
7. «docs/v2/principios.md (Decisiones: El kernel en modulos)» y la frase citada: no se garantiza la ubicación literal; obliga a inventar el reemplazo exacto.

## DRY-RUN

Lecturas: §3 del draft, `check_rings.clj`, `pending-graph-crossings`, `bb.edn`, `bin/`, `AGENTS.md`, `README.md`, docs citados y anclas de `kimun/*.clj`. Cambios: `git mv` en orden kernel, lib, legacy, ops, face; renombrados y requires; reescritura de rings y deuda; anclas y docs. Dependencias: tarea previa integrada en main, pod treesitter, `memcap`, worktree limpio. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, pytest, vitest, build y playwright.

## FUTURO

La integración de `task-cortar-los-cruces-de-modulo-antes-de-mover` en main la resuelve otro nodo; las ambigüedades 1–7 requieren decisión humana; el ejecutor produce `REPORT.md` y evidencia.
