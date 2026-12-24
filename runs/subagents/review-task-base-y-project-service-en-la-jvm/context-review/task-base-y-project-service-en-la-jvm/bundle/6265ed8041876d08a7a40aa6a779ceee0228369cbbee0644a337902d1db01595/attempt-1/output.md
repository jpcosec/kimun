## REFORMULACION

- **Propósito:** Pasar el proceso residente de kimun a una base service con su project en la JVM. La CLI lo lanza, le habla por socket y lo reemplaza cuando su versión difiere.
- **Resultado:** `bases/cli` sin resident ni las heurísticas `stale-*` y `resident-misses-group?`. Una base `bases/service` con socket, candado, ciclo de vida y caché de sesión, que llama a la interface de command. Un `projects/service`. Un componente que lanza procesos. Tests de arranque, petición y parada; de reemplazo por build distinto; y de escritura cortada no repetida.
- **Repo:** kimun, rama `refactor/base-service` sobre `main`.
- **Límites:** Quedan fuera hilos, flujo, serve, mcp, heartbeat y repl por socket (tarea siguiente), la retirada de la ejecución local y el release.

## AMBIGUEDADES

1. "El cliente lanza java con el classpath o jar del project": no elige mecanismo. Obligaría a decidir el método de despliegue.
2. "el componente que lanza procesos y sus tests": no dice nombre, ubicación ni contrato. Obligaría a inventarlos.
3. "ping trae versión de protocolo e identidad del build": no define el formato de la identidad (hash, versión, marca de tiempo). Obligaría a elegirlo.
4. "Una petición ya enviada que se corta da error tipado": no nombra el tipo de error ni cómo se detecta el corte. Obligaría a inventar ambos.
5. "Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, cortes 2 y 3": el documento no está en el input y "cortes 2 y 3" no es verificable. Obligaría a suponer su contenido.
6. "current_node: ritual-execution" con "history: []", y "pills: []", "atoms: []": el input no incluye los rituales del Board ni átomos. Obligaría a inventar el contexto de ejecución.
7. "depends_on: task-los-comandos-salen-de-la-cli-a-un-componente-command": no consta el estado de esa dependencia, aunque "la interface de command" presupone que ya existe. Obligaría a asumir que está cerrada.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** el TaskDoc; el documento de diseño (cortes 2 y 3); `bases/cli` actual (resident, `stale-*`, `resident-misses-group?`); la interface de command.
- **Cambios previstos:** crear `bases/service` (socket, candado, ciclo de vida, caché de sesión) delegando en command; crear `projects/service`; añadir el componente lanzador en la CLI; retirar resident y las heurísticas de `bases/cli`.
- **Dependencias:** la tarea de comandos cerrada.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y los tres tests de Done When.

## FUTURO

- Un humano decide el mecanismo de despliegue (classpath o jar) y el formato de identidad del build.
- Un humano decide el tipo de error tipado.
- Un humano confirma el contenido de los cortes 2 y 3 y el estado de la dependencia.
- Un nodo ejecutor, si se aporta el contexto, diseña el componente lanzador y sus tests.
