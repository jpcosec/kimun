## REFORMULACION

Encargo de refactor en el repo `kimun` (`/home/jp/proyectos/kimun`): renombrar y mover namespaces de `src/` y `test/` para que cada uno viva bajo el prefijo de su módulo según `docs/v2/drafts/diseno-kernel-en-modulos.md` §3, y reescribir `scripts/check_rings.clj` para imponer esas reglas de dependencia, incluida la deuda de `kimun.legacy`. Resultado: sin namespaces `kimun.host.`, `kimun.engine.`, `kimun.surface.`, `kimun.plugins.`, `kimun.cli.` ni `kimun.graph.`; `bb lint` aplica §3; suite e invariantes verdes; anclas sin roturas nuevas. Límites: no cambiar comportamiento, comandos CLI ni herramientas MCP; no reordenar `kimun.legacy`; no borrar el store viejo; no tocar `docs/archive` ni `runs/`. Depende de `task-cortar-los-cruces-de-modulo-antes-de-mover`, ya integrada.

## AMBIGUEDADES

1. «docs/v2/drafts/diseno-kernel-en-modulos.md §3 fija el mapa namespace -> modulo» — el input no incluye §3; el ejecutor debe inventar la tabla, las reglas y el alcance exacto de `kimun.legacy`.
2. «En el mismo worktree y rama que la tarea anterior, ya integrada» — no se nombran worktree ni rama; obliga a descubrirlos o inventarlos.
3. «un mapa de deuda nombrado en check_rings» — no se especifica nombre, forma ni criterio de decrecimiento.
4. «el REPORT lo lista» — no hay ruta, formato ni destinatario del REPORT.
5. «bb lint aplica las reglas de §3» frente a «scripts/check_rings.clj hace cumplir» — no se define cómo se conectan `bb lint` y `check_rings.clj`.
6. «poner al dia … docs/v2/principios.md (Decisiones: El kernel en modulos)» — no se indica el texto esperado ni si basta una entrada.

## DRY-RUN

Lecturas: TaskDoc, §3 del draft, `principios.md`, `check_rings.clj`, `bb.edn`, `AGENTS.md`, `README.md`, anclas de `kimun/*.clj`, requires y `requiring-resolve`. Cambios: `git mv` por orden kernel→lib→legacy→ops→face; actualización de requires, scripts, `bin/`, resources y strings; reescritura de rings y mapa de deuda; actualización de anclas y docs. Dependencias: tarea anterior integrada, §3 disponible, baseline verde. Validaciones futuras: las seis listadas en `Validation`. Sin ejecutar nada.

## FUTURO

Un humano debe aprobar la tabla de §3, el nombre del worktree/rama, el nombre y forma del mapa de deuda y el texto de `principios.md`. Otro nodo puede producir el REPORT y la evidencia en `runs/subagents/2026-11-29-task-namespaces-por-modulo-y-regla-en-check-rings/`.
