## REFORMULACION
Encargo ejecutable (`task.code`) en el repo kimun. Propósito: una política declarada como hook decide qué hacer con aportes de modelos (`:accept`/`:propose`/`:discard`) y persiste propuestas y decisiones como datos de aprendizaje que sobreviven a `reload!`. Resultado: evento `:contribution` y efecto `:decide` en action.hooks; registro atómico `kimun/contributions.edn`; ops `contribute!`, `proposals`, `accept/dismiss/replace-proposal` y `contribution-log`; puerto `Contributor` con adaptador falso sin red; nota en diseño §5.9. Límites: ninguna llamada real a LLM ni cliente de red, sin permisos por proyecto, sin umbrales automáticos, sin web; respeta `--read-only` y `:before-write`; bb bajo flock/memcap; evidencia en `runs/subagents/2026-11-30-task-aportes-de-modelos/`.

## AMBIGUEDADES
1. "con su rama (a mano: uno nuevo desde main)" — no aclara si usar dispatch o crear worktree/rama a mano; obligaría a inventar el procedimiento.
2. ":r tiene que ser una relación declarada" — no define cómo verificarlo; obligaría a inventar el criterio.
3. "action/ambiguous-policy al cargar la sesión" — «cargar la sesión» no se define; obligaría a inventar el punto de validación.
4. ":context" figura en el esquema de eventos sin definición; obligaría a inventar su contenido.
5. "(replace-proposal id {:r :a :b} reason) | con {:by a :to file}" — la barra no aclara si son alternativas o combinables; obligaría a inventar la firma.
6. ":id ... (r a b) como hoy" — no dice qué pasa si el mismo (r a b) se propone dos veces; obligaría a inventar deduplicación.
7. "NOTA DE HOST (2026-12-01)" contradice la fecha del encargo (2026-11-30); obligaría a decidir cuál rige.

## DRY-RUN
Lecturas: TaskDoc, AGENTS.md, decisiones-pendientes.md, diseño §5.9, action/hooks, `projection.write/save!`, ops/sdk, sdk-catalog-entries, tests de kernel/action y ops. Cambios: hooks, registro y migración de proposals/accept/dismiss, nuevas ops, puerto+stub, doc. Dependencias: worktree/rama desde main, pod treesitter, memcap y lock. Validaciones futuras: bb test, bb oracle, include check, declare anchors, suite web (pytest/vitest/build/playwright) y grep sin cliente de red.

## FUTURO
El coordinador escribe REPORT.md; deskops o un humano crea worktree y rama; un humano resuelve la nota de host y aprueba; el adaptador real de System One/LLM queda pendiente.
