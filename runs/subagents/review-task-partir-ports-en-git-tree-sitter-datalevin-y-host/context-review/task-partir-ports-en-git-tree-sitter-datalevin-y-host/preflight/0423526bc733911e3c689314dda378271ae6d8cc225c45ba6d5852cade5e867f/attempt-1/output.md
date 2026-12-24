## REFORMULACION

- **Propósito:** eliminar el brick `ports`, agrupado por rol técnico, y repartir sus componentes en bricks con nombre que diga qué son.
- **Resultado:** `components/ports` deja de existir. Cada módulo va a su destino: `ports.git` y `ports.seen` a git, `ports.treesitter` a tree-sitter, `ports.pod` se borra, `ports.datalevin` a datalevin, `core`, `default`, `hash`, `lazy`, `text` y `ulid` a host, `ports.contracts` a contract, `ports.exec` a action y `ports.contributor` a contributor. Los tests se mueven con su código y las referencias vigentes se actualizan.
- **Repo:** kimun, rama `refactor/sin-ports`, a partir de `main` sin runtime.
- **Límites:** no cambiar comportamiento ni el motor de datos. Excluir `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`. Depende de `task-deshacer-runtime-…`.

## AMBIGUEDADES

1. "con una sola interface": no dice cuál ni cómo unificar `core`, `default`, `hash`, `lazy`, `text` y `ulid`. Obligaría a inventar el contrato del host.
2. "ports.pod se borra porque solo repetía funciones de treesitter": no aclara si hay funciones sin equivalente en tree-sitter que deban migrarse. Obligaría a asumir que la duplicación es total.
3. "referencias en código, scripts y docs vigentes": "vigentes" solo se define por exclusión. Obligaría a decidir qué documentos cuentan como vigentes.
4. "sobre main sin runtime": el estado de la dependencia no consta (`status: draft`). Obligaría a asumir que `task-deshacer-runtime` ya está cerrada.
5. "ports.seen van a git": no dice si `seen` se fusiona en el namespace de git o conserva su propio brick.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** `components/ports/` y sus tests; `deps.edn` y los projects cli, http y mcp; referencias a `kimun.ports` en código, scripts y docs; estado de `task-deshacer-runtime`.
- **Cambios previstos:** mover cada componente con sus tests a su brick destino; borrar `ports.pod`; renombrar namespaces; actualizar `require`s y referencias; borrar `components/ports`.
- **Dependencias:** la tarea previa completa y la rama creada desde `main`.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, búsqueda de `kimun.ports` fuera de las exclusiones y confirmación de que `components/ports` no existe.

## FUTURO

- Un humano decide la interface única del host y si las funciones de `ports.pod` requieren migración (ver ambigüedades 1 y 2).
- Un humano decide qué documentos son "vigentes" (ambigüedad 3).
- El ejecutor produce los commits y la evidencia de cierre `tests` y `commit`.
