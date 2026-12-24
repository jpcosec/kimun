## REFORMULACION

- **Propósito:** que cli, http y mcp deleguen los comandos en un componente `command` común, en vez de que http y mcp reciban una función `:run` inyectada desde la base cli (unas 4.100 líneas).
- **Resultado:** un componente `command` nuevo, con argv, entorno y directorio como entrada del envelope. bases/cli queda solo con entrada, salida y residente. La lista de comandos y su ayuda no cambian.
- **Repo:** kimun (Polylith), rama `refactor/componente-command` sobre `main`.
- **Límites:** no cambian nombres, opciones, salida ni códigos de los comandos. No entra el servicio (tareas siguientes). No se mueve la lógica de cada comando a su componente dueño (tarea aparte).

## AMBIGUEDADES

1. "sdk por grupos": el input dice "Rama refactor/componente-command sobre main con sdk por grupos", pero no define qué es.
2. "la función :run que main inyecta": no se especifica la firma de la interface de `command`, ni cómo http y mcp la llaman.
3. "argv, entorno y directorio dan el envelope": no se define la forma del envelope.
4. "esos grupos los agrega la base por argumento": no se indica el mecanismo ni el nombre de ese argumento.
5. "residente para serve, mcp o resident": "residente" no tiene definición, y "serve" y "mcp" aparecen como si fueran grupos.
6. "Los tests de componentes que requieren kimun.cli.main": no dice cuáles tests, así que no se puede saber qué pasar a la interface.
7. "la lista de comandos y su ayuda son idénticas a las de antes, comprobado con un test": no hay línea base ni dice qué test la compara.
8. "bb test" y "scripts/test_jvm.sh": no se indica qué suite cubre qué.
9. "Fuera: mover la lógica de cada comando": pero "Implementation Path" incluye `commands/*` en `command`. No queda claro qué parte es mover y qué parte es lógica.
10. `depends_on` apunta a `task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige`, y su estado no viene en el input.

## DRY-RUN

- **Lecturas:** el TaskDoc; `docs/v2/drafts/diseno-servicio-y-cli.md` (no recibido); `bases/cli`, `bases/http`, `bases/mcp`, `main`, `projects` y los tests. No llegaron rituales del Board, pills ni átomos: sus listas están vacías.
- **Cambios previstos:** crear el componente `command`; mover args, specs, errors, `commands/*` y la tabla de grupos; eliminar `:run` de main; hacer que http y mcp llamen a la interface de `command`; mover los tests que requieren `kimun.cli.main`; agregar un test de lista y ayuda.
- **Dependencias:** que la tarea `dar-vuelta-sdk` esté cerrada.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y el test de lista y ayuda. Se verificará que `bases/http` y `bases/mcp` no reciban `:run` y que `bases/cli` no tenga `commands/`.

## FUTURO

- Un humano debe definir la interface de `command`, el envelope y el mecanismo de grupos por argumento.
- Un humano debe decidir si la tarea de mover la lógica de cada comando queda aparte.
- Un humano debe confirmar el estado de la dependencia.
- Un ejecutor debe escribir el test de línea base de lista y ayuda antes de tocar código.
