REFORMULACION

Nodo ejecutable (`task.refactor`), no agregado. Propósito: sacar del kernel piezas que no cumplen el criterio de `modulos.md` y dejar `kimun.kernel.query` solo con Datalog. Resultado: mover con `git mv` y renombrar seis namespaces (`base.envelope`→`face.envelope`; `ports.author`→`ops.author`; `query.views|traversal|model|graph`→`lib.views.*`), trasladar `node-id` a `kernel.base.ref`, actualizar requires/strings y ajustar `check_rings` y docs, sin cambiar comportamiento de CLI, MCP, HTTP ni bridge. Repo: worktree `/home/jp/proyectos/kimun-kernel2`, rama `feat/kernel-fuera`. Límites: no tocar `kernel.graph.types`, Arboles/Anclaje ni comportamiento; no añadir `pending-crossings`; evidencia en `runs/subagents/2026-11-30-task-sacar-del-kernel-lo-que-no-es-kernel/`; `REPORT.md` lo escribe el coordinador.

AMBIGUEDADES

1. “La funcion node-id de kimun.kernel.query.graph pasa a kimun.kernel.base.ref” y también “kimun.kernel.query.graph -> kimun.lib.views.graph”. Si `graph` solo contiene `node-id`, no queda claro qué se mueve a `lib.views.graph`; obligaría a inventar el contenido restante o si ese namespace desaparece.

2. “agregar el prefijo kimun.lib.views. si su lista de externas lo necesita, y que ops y face sigan pudiendo lo que pueden”. No define reglas exactas; obligaría a inventar permisos de rings si `check_rings.clj` no los hace evidentes.

3. Validación: “flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test”, frente a “todo bb y bin/kimun corre como flock /tmp/kimun-bb.lock env KIMUN_POD=... ~/bin/memcap 3 bb ...”. No queda claro si los comandos listados deben llevar `env KIMUN_POD`; obligaría a inventar la invocación exacta.

4. “1228 tests salvo ajuste justificado”. No define qué ajuste es justificable; obligaría a inventar el criterio de aceptación.

5. “con una nota fechada”. No fija formato ni contenido; obligaría a inventar la nota.

DRY-RUN

Lecturas: TaskDoc, `modulos.md`, `scripts/check_rings.clj`, `bb.edn`, requires de `src/`, `test/`, `scripts/`, `resources/`, `kimun/*.clj`, bridge y docs citados. Cambios: extraer `node-id` a `base.ref` y actualizar sus dos llamadores; mover los seis namespaces en src y tests espejo; reescribir requires/strings; ajustar rings; actualizar docs. Dependencias: worktree/rama ya creados, pod treesitter, `flock`/`memcap`; Playwright sin `flock`. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors`, `bb lint` (exigido por Done When), pytest/vitest/build/playwright. Sin ejecutar.

FUTURO

El coordinador crea worktree/rama y redacta `REPORT.md`; el ejecutor produce evidencia; un humano decide cualquier ajuste de tests o regla de rings que el repo no determine.
