## REFORMULACION
- **Propósito:** eliminar el brick `runtime` y repartir su contenido en componentes que nombran lo que son, según la guía de Polylith.
- **Resultado:** `components/runtime` no existe. Su código y tests pasan a `project-session`, `plugin`, `envelope`, `workspace`, `document-fields`, `seen` y `ports`. Los projects `http` y `mcp` llevan solo los bricks que usan. Ningún archivo vigente nombra `kimun.runtime`.
- **Repo:** kimun, rama `refactor/sin-runtime` sobre `main`, con `ops` ya repartido.
- **Límites:** no cambia comportamiento. Excluye `runs`, `desk`, `docs/v2/drafts` y `bitacora.md`.

## AMBIGUEDADES
1. "Vigente es todo menos runs, desk, docs/v2/drafts y bitacora.md". No define "vigente" ni dice si otros directorios históricos cuentan. Para verificar "ningún archivo vigente" habría que decidir el alcance del grep.
2. "runtime.plugins se parte en project-session (... plugins de base)". No dice si "plugins de base" y `types`/`view` van a `project-session` o a `plugin`.
3. "los projects http y mcp llevan solo los bricks que usan". No lista qué usan, así que habría que deducirlo del código.
4. "runtime.pod a ports, de donde saldrá con tree-sitter en la tarea de ports". No aclara si `ports` debe existir tras esta tarea ni cómo queda `pod` mientras tanto. Además, "ports" es un rol técnico, lo que contradice el criterio de nombrar lo que es.
5. "declare junta varias cosas". No dice si `declare` entra en alcance. Scope solo menciona `components/runtime`.
6. "task-deshacer-ops-..." aparece en `depends_on`, pero su estado no consta.

## DRY-RUN
- **Lecturas:** `components/runtime` (fuentes y tests), dependencias de los projects `http`, `mcp` y `cli`, y referencias a `kimun.runtime` fuera de las exclusiones.
- **Cambios previstos:** crear los componentes de destino, mover fuentes y tests con su código, reescribir `ns` y requires, ajustar los `deps` de cada project y eliminar `components/runtime`.
- **Dependencias:** la tarea de `ops` debe estar cerrada. `ports` debe existir o crearse en esta tarea.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y un grep de `kimun.runtime` sobre los archivos vigentes sin resultados.

## FUTURO
- Un humano decide el alcance de "vigente" y el destino de `declare`, `pod` y el nombre de `ports`.
- Un ejecutor futuro produce el commit y la evidencia de tests que exige `closeout_evidence`.
