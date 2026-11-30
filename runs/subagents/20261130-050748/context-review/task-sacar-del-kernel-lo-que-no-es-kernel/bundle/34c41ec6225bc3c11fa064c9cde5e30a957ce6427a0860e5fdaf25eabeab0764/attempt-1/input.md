FILE:desk/tasks/task-sacar-del-kernel-lo-que-no-es-kernel.md
---
sldb:
  by: agent
  at: '2026-11-30T05:03:39Z'
  authority: generated
  via: create_document
id: task-sacar-del-kernel-lo-que-no-es-kernel
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-sacar-del-kernel-lo-que-no-es-kernel-jp-lo-aprobo-para-registrar-2026.md
---

# Sacar del kernel lo que no es kernel

## Rationale

_Explain why this task exists or the business driver behind it._

JP aprobo el 2026-11-30 sacar del kernel cinco piezas que solo usan librerias, ops o caras (drawer task-sacar-del-kernel-lo-que-no-es-kernel-jp-lo-aprobo-para-registrar-2026). El criterio es el de ~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modulos.md: el kernel casi nunca cambia, y lo que lo usan pocos y cambia es libreria. Con esto Consulta queda con un solo lenguaje (Datalog).

## Goal

_Describe the concrete result this task must produce._

kimun.kernel.base.envelope, kimun.kernel.ports.author, kimun.kernel.query.views, kimun.kernel.query.traversal, kimun.kernel.query.model y kimun.kernel.query.graph salen del kernel a sus destinos, sin cambiar comportamiento de CLI, MCP, HTTP ni bridge.

## Scope

_State what is in scope and what is out of scope._

Dentro: mover con git mv (src y tests espejo) y renombrar: kimun.kernel.base.envelope -> kimun.face.envelope; kimun.kernel.ports.author -> kimun.ops.author; kimun.kernel.query.views -> kimun.lib.views.views; kimun.kernel.query.traversal -> kimun.lib.views.traversal; kimun.kernel.query.model -> kimun.lib.views.model; kimun.kernel.query.graph -> kimun.lib.views.graph. La funcion node-id de kimun.kernel.query.graph pasa a kimun.kernel.base.ref (kimun.kernel.support.support y lib.views.graph la llaman desde ahi). Actualizar todos los requires y strings de namespace en src/, test/, scripts/, bb.edn, resources/, kimun/*.clj y prototypes/kimun-web/bridge. Ajustar scripts/check_rings.clj: agregar el prefijo kimun.lib.views. si su lista de externas lo necesita, y que ops y face sigan pudiendo lo que pueden. Poner al dia docs/v2/03-estandares-de-codigo.md §1, AGENTS.md si nombra estos namespaces, la tabla de §3 de docs/v2/drafts/diseno-kernel-en-modulos.md (con una nota fechada) y docs/v2/principios.md si los nombra. Fuera: kimun.kernel.graph.types (dudoso, no se mueve), Arboles y Anclaje (otra tarea), cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree /home/jp/proyectos/kimun-kernel2, rama feat/kernel-fuera, creado desde main por el coordinador. Orden: mover node-id a base.ref y actualizar sus dos llamadores; despues los seis movimientos; despues check_rings y docs. DECISIONES: (a) lib.views puede requerir kernel y lib, y ops y face pueden requerir lib.views, como toda lib. (b) lib.notation requiere lib.views (lib a lib, permitido). (c) kimun.lib.declare u otras libs que usen envelope o author no deben existir; si aparece un uso desde kernel o lib de face.envelope u ops.author, se reporta y se resuelve pasando el valor como argumento desde ops, nunca agregando una entrada a pending-crossings. (d) La entrada existente de pending-crossings (base.canon -> ports.core) no se toca. (e) Comandos: todo bb y bin/kimun corre como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb ...; las e2e de playwright van sin flock. (f) Evidencia y salidas en runs/subagents/2026-11-30-task-sacar-del-kernel-lo-que-no-es-kernel/; el REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error; 1228 tests salvo ajuste justificado)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

Ninguno de los seis namespaces existe bajo kimun.kernel.; node-id esta en kimun.kernel.base.ref; kimun.kernel.query solo contiene datalog; bb lint pasa sin entradas nuevas en pending-crossings; la suite y los invariantes estan verdes; evidencia en runs/subagents/2026-11-30-task-sacar-del-kernel-lo-que-no-es-kernel/.

FILE:instruccion
Cold-bundle de la tarea task-sacar-del-kernel-lo-que-no-es-kernel: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error; 1228 tests salvo ajuste justificado)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

