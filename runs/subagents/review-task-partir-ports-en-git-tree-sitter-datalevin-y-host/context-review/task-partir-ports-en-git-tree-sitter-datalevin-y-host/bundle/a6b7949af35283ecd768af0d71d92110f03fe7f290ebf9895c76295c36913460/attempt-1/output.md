**REFORMULACION**

- **Propósito:** eliminar el brick `ports` por rol técnico y reemplazarlo por componentes nombrados según qué integración son, siguiendo la guía de Polylith que cita el TaskDoc.
- **Resultado:** `components/ports` deja de existir. `ports.git` y `ports.seen` pasan a `git`; `ports.treesitter` a `tree-sitter`; `ports.pod` se borra; `ports.datalevin` a `datalevin`; `core`, `default`, `hash`, `lazy`, `text` y `ulid` a `host`; `ports.contracts` a `contract`; `ports.exec` a `action`; `ports.contributor` a `contributor`. Los tests van con su código y se actualizan referencias.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/sin-ports`, sobre `main`.
- **Límites:** sin cambio de comportamiento ni del motor de datos. Excluidos de la actualización de referencias: `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`.

**AMBIGUEDADES**

1. "con una sola interface": el TaskDoc no indica qué interface ni dónde vive. Obligaría a inventar el contrato de `host`.
2. "ports.pod se borra porque solo repetía funciones de treesitter": la equivalencia no está verificada. Borrar exigiría asumirla, lo que choca con "Fuera: cambiar comportamiento".
3. "ports.git y ports.seen van a git": no dice si `seen` queda como namespace interno o como componente con nombre propio.
4. "ports.contracts a contract": no dice si `contract` ya existe o se crea, ni si el nombre cambia de plural.
5. "sobre main sin runtime": `depends_on` apunta a `task-deshacer-runtime…`, pero el texto no confirma que esa tarea esté cerrada en `main`. Obligaría a asumir el estado de la base.
6. "ningún archivo vigente nombra kimun.ports" frente a "todo menos runs, desk, docs/v2/drafts y bitacora.md": no queda claro si las exclusiones cuentan como no vigentes para el criterio de listo.

**DRY-RUN** (hipotético, sin ejecutar)

- **Lecturas:** árbol de `components/ports`, `project.edn` de los proyectos cli, http y mcp, y búsqueda de `kimun.ports` fuera de las exclusiones.
- **Cambios previstos:** mover cada componente a su brick destino, renombrar namespaces, actualizar dependencias en `workspace`/`project.edn` y referencias en código, scripts y docs. Borrar `ports.pod` y `components/ports`.
- **Dependencias:** la tarea `task-deshacer-runtime…` debe estar cerrada en `main`.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y `grep` de `kimun.ports` sobre el alcance vigente.

**FUTURO**

- Un humano decide si `ports.pod` puede borrarse tras comparar su comportamiento con `treesitter`.
- Un humano elige la interface única de `host`.
- Un humano confirma la base de la rama y si `desk` cuenta como vigente.
- Un ejecutor futuro hace el commit con la evidencia de `tests` y `commit`.
