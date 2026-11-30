## REFORMULACION

**Propósito:** reorganizar `src/` y `test/` de kimun para que cada namespace viva bajo el prefijo de su módulo (kernel.{base,ports,graph,query,trees,anchoring,projection,support}, lib.*, legacy.*, ops.*, face.*), y reescribir `scripts/check_rings.clj` para que haga cumplir las reglas de dependencia de `docs/v2/drafts/diseno-kernel-en-modulos.md` §3.

**Resultado:** namespace movidos, `check_rings` con rings por módulo y `pending-crossings` de deuda legacy, anclas y docs (`AGENTS.md`, `README.md`, `03-estandares`, `principios.md`) al día.

**Repo:** worktree `/home/jp/proyectos/kimun-kernel`, rama `feat/kernel-modulos`.

**Límites:** fuera cambiar comportamiento, nombres de CLI/MCP, reordenar `kimun.legacy`, borrar el store viejo, `docs/archive` y `runs/`.

## AMBIGUEDADES

1. "kernel.ports = kernel.ports (pasa a kernel.ports.core) y host.{hash, lazy, ...}" — no queda claro si todo `host.*` pasa a `kernel.ports.*` o si solo el namespace `ports` se renombra. Obliga a inventar el destino de `host.*`.
2. "plugins.graph-db (pasa a kernel.query.graph), graph.model (kernel.query.model)" — el paréntesis a veces lleva "pasa a" y a veces no; ¿los paréntesis sin marca son renombres? Obliga a adivinar.
3. "se permiten donde hoy se permiten en el ring de origen de cada namespace" — exige los rings actuales, no incluidos. Obliga a inferir la allowlist externa.
4. "con el mismo contrato que el pending-graph-crossings actual" — remite a un artefacto no presente en el input.
5. "La regla de def global mutable" — no define qué formas cuentan. Obliga a inventar el criterio sintáctico.

## DRY-RUN

**Lecturas:** árbol `src/`/`test/`, `bb.edn`, `scripts/check_rings.clj`, §3 del draft, `kimun/*.clj` (anclas), docs citados.
**Cambios previstos:** `git mv` en orden kernel→lib→legacy→ops→face; reescribir `require`/`requiring-resolve`/strings; reescribir `check_rings` (rings + `pending-crossings` + `def` mutable); actualizar anclas y docs.
**Dependencias:** tarea `task-cortar-los-cruces-de-modulo-antes-de-mover` integrada y rebase sobre `main`.
**Validaciones futuras:** las seis del TaskDoc (`bb test`, `bb oracle`, `include check`, `declare anchors`, `pytest`, `vitest/build/playwright`).

## FUTURO

Otro nodo/humano debe: resolver archivos no mapeados y registrarlos en REPORT (decisión a); poblar `pending-crossings` con cruces nuevos (b); autorizar el rebase/merge de la tarea previa; aprobar el texto final de `principios.md`; y aportar los rings de origen para la allowlist externa.
