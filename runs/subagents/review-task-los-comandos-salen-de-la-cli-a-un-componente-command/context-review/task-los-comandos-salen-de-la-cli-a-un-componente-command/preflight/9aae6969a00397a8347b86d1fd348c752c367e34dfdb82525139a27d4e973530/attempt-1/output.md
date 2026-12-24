REFORMULACION

- **Propósito:** desacoplar los comandos de la base `cli` para que `cli`, `http` y `mcp` consuman un único componente `command`, eliminando la función `:run` que `main` inyecta a `http` y `mcp`.
- **Resultado:** un componente `command` nuevo que recibe argv, entorno y directorio y produce el envelope; `bases/cli` queda solo con entrada, salida y residente; la lista de comandos y su ayuda permanecen idénticas, verificadas por un test.
- **Repo:** kimun (Polylith), rama `refactor/componente-command` sobre `main`, con sdk organizado por grupos. Diseño de referencia: `docs/v2/drafts/diseno-servicio-y-cli.md`, corte 1.
- **Límites:** dentro de `bases/cli`, `bases/http`, `bases/mcp`, el componente `command` nuevo, `projects` y tests. Fuera: renombrar comandos, cambiar opciones, salida o códigos de salida; el servicio; mover la lógica de cada comando a su componente dueño.

AMBIGUEDADES

1. **"la base cli queda con entrada, salida y residente"**: no define qué grupos de `main` son "residente" frente a "entrada". Obligaría a inventar la frontera exacta.
2. **"esos grupos los agrega la base por argumento, sin que el componente conozca una base"**: no especifica la firma ni el mecanismo de paso de grupos (mapa, lista, función). Obligaría a inventar la interfaz.
3. **"Van a command: args, specs, errors, commands/* y la tabla de grupos de main"**: la tabla de grupos de `main` es tanto de la base como de command; no está claro si se mueve o se duplica. Obligaría a decidir.
4. **"Los tests de componentes que requieren kimun.cli.main pasan a la interface de command"**: no se indica qué tests concretos ni qué sustituto exacto. Obligaría a inventar el reemplazo.
5. **"la lista de comandos y su ayuda son idénticas a las de antes, comprobado con un test"**: no se indica si el test compara contra una salida capturada previamente o contra una lista fija. Obligaría a elegir el oráculo.

DRY-RUN (hipotético, sin ejecutar)

- **Lecturas previas:** `docs/v2/drafts/diseno-servicio-y-cli.md`; `bases/cli` (`main`, `commands/`, tabla de grupos); `bases/http` y `bases/mcp` (puntos donde se usa `:run`); `projects` para declarar el nuevo componente.
- **Cambios previstos:** crear el componente `command` con args, specs, errors y commands/*; sustituir la inyección de `:run` en http y mcp por la interface de `command`; eliminar `commands/` de `bases/cli`; reducir `main` a entrada, salida y residente; migrar los tests de componentes que hoy requieren `kimun.cli.main`.
- **Dependencias:** la tarea depende de `task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige`, que debe estar cerrada antes.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, más un test de paridad de la lista de comandos y ayuda frente al estado previo.

FUTURO

- Decidir la frontera exacta entre entrada, salida y residente (humano o nodo de diseño).
- Definir la firma de la interface de `command` y del paso de grupos opcionales (nodo de diseño).
- Elegir el oráculo del test de paridad (humano).
- Reescribir los tests afectados y mover la lógica de cada comando a su componente dueño, que es tarea aparte (ejecutor posterior).
