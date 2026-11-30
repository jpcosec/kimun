REFORMULACION
Propósito: ejecutar el primer corte del módulo Acción del kernel: hooks declarativos, ejecutables y con efectos controlados. Resultado: `kimun.kernel.action` con `def-hook`, hooks en grafo/Datalevin, disparo manual y antes de escritura, efectos `:calculate`/`:reject`, cuatro compuertas, registro como proposición calculada, puerto `Exec`, operaciones SDK `(hooks)` y `(run-hook ...)`, regla `check_rings`, pruebas y docs. Repo: worktree `/home/jp/proyectos/kimun-kernel2`, rama `feat/kernel-fuera`, tras integrar `task-arboles-y-anclaje-...` y rebasar sobre `main`. Límites: fuera disparo por ancla/estado, efectos observar/proponer, comandos shell, bridge/web y endpoint nuevo.

AMBIGUEDADES
1. “`:when <consulta Datalog en vector, opcional>`” y “si da vacio no corre”: no define si omitir `:when` equivale a ejecutar siempre. Obligaría a inventar esa semántica.
2. “la fn Clojure evaluada en el mismo sci aislado de las declaraciones” frente a “nunca sci directo en el kernel”: no aclara dónde vive el SCI del hook. Obligaría a inventar el reparto kernel/ops.
3. “lo calculado se agrega a la sesion como proposiciones :calculated”: falta API y forma exacta de inserción. Obligaría a inventar el mecanismo de sesión.
4. “bb lint aplica la regla del modulo action” aparece en Done When, pero no en Validation. Obligaría a inventar si `bb lint` es cierre obligatorio.
5. “con su autor :by de la metadata como toda declaracion”: no detalla de qué metadata ni formato. Obligaría a inventar la extracción del autor.

DRY-RUN
Un ejecutor futuro leería spec `hooks.md`, `lib.session/lib.declare`, ops de `kernel.graph.db`, esquema Datalevin, `query.datalog`, `ports`, `projection.write/save!`, SDK y pruebas/docs existentes. Cambiaría: vocabulario `def-hook` y op `:def-hook`; atributos `:hook/name`, `:hook/spec-edn`; `action.hooks/select` y `run!`; protocolo `ports.exec` e implementación SCI en ops; composición `:before-write`; ops SDK; `check_rings`; tests y docs. Depende de la tarea de árboles integrada, SCI aislado, Datalevin y comandos con `flock`, `memcap` y `KIMUN_POD`. Validaría después: `bb test`, `bb oracle`, `bin/kimun include check`, pytest/vitest/build/playwright, más lint e invariantes del Done When. Sin ejecutar nada.

FUTURO
Otro nodo integra y rebasa la dependencia; el coordinador escribe `REPORT.md` en `runs/subagents/2026-11-30-task-modulo-accion-primer-corte/`; un humano decide aceptación/cierre y resuelve las ambigüedades anteriores.
