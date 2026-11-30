REFORMULACION
Propósito: eliminar los seis cruces de módulo de §1 y separar `plugins.authoring` antes de mover o renombrar, para que el renombre posterior sea mecánico. Resultado: los ocho cortes del Scope hechos; ningún require eliminado en su namespace origen; `authoring` partido en `kimun.plugins.write-seen` y `plugins.authoring`; sin cambio de comportamiento salvo la excepción única de `seen-baseline` y `bin/kimun declare anchors` sobre `.kimun/seen.edn` sin `store.edn`. Repo: worktree `/home/jp/proyectos/kimun-kernel`, rama `feat/kernel-modulos`. Límites: no mover ni renombrar namespaces, no tocar `kimun.legacy`, no cambiar nombres CLI/MCP, no borrar función pública sin mover llamadores; destinos fijos de DECISIONES (a); evidencia en `runs/subagents/2026-11-30-task-cortar-los-cruces-de-modulo-antes-de-mover/`.

AMBIGUEDADES
1. “todo bb o bin/kimun corre como flock … ~/bin/memcap 3 bb” frente a Validation con “bb oracle” y “bin/kimun include check” sin envoltorio. Obliga a decidir si la regla también aplica a validación.
2. “Cada corte lleva su prueba dirigida” no fija archivo, nombre ni comando para los cortes no nombrados. Obliga a inventar el alcance de cada prueba.
3. “la anotacion de certeza (:certainty, zona) la agrega la operacion en plugins.sexpr-sdk” no nombra la operación ni el campo exacto de zona. Obliga a inventar API si no se deriva del código.
4. “el puerto recibe esquema y tx-data ya traducidos” no fija firma, orden ni nombres del puerto. Obliga a inventar la interfaz.

DRY-RUN
No es agregado: es una tarea ejecutable. Lecturas: task doc, diseño §1, namespaces citados, `seen_test`/`declare_anchors_test`, bridge tests y e2e. Cambios: ocho cortes secuenciales, uno por punto; por corte mover lógica al destino fijo, actualizar requires/llamadores, añadir o ajustar prueba dirigida y ejecutar grep del require eliminado. Dependencias: `host.seen` existente; worktree/rama; comandos bajo `flock`/`memcap` salvo e2e. Validaciones futuras: `bb test`, `bb oracle`, include check, pytest bridge, vitest/build/playwright; `REPORT.md` en la ruta de evidencia.

FUTURO
Otro nodo hará el renombre o movimiento mecánico posterior. Un humano revisará `REPORT.md`, aceptará la excepción de `seen.edn` y decidirá el pase a la siguiente tarea; `kimun.legacy` queda para después.
