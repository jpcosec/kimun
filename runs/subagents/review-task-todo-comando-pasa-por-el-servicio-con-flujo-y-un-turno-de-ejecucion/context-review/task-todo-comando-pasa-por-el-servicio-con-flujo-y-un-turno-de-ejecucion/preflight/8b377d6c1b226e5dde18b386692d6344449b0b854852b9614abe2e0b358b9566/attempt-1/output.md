**REFORMULACION**
- **Propósito:** que serve, mcp, heartbeat, repl, `--stdin` y el proceso de code eval entren por el socket del servicio, sin abrir otra copia de kimun.
- **Resultado:** protocolo del servicio con respuesta en partes; base service; http y mcp como adaptadores que serve enciende; cliente que retransmite stdio; projects. Un hilo por conexión y un solo turno de ejecución, con flujos y espera de code eval fuera del turno. Se cumple si `projects/http` y `projects/mcp` no existen y pasan tres tests: code eval con una `sdk/*` sin bloquearse, dos peticiones a la vez, y mcp con serve por el socket.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/servicio-flujo`, diseño en `docs/v2/drafts/diseno-servicio-y-cli.md` (corte 4).
- **Límites:** no cambiar rutas, herramientas ni opciones; no lecturas concurrentes; no quitar la ejecución local. Depende de `task-base-y-project-service-en-la-jvm`.

**AMBIGUEDADES**
1. "un solo turno de ejecución" frente a "otro hace dos peticiones a la vez" y a "lecturas concurrentes" fuera de alcance. El input no define qué es un turno ni si la segunda petición espera o se rechaza. Obligaría a inventar el alcance del candado.
2. "quitar la ejecución local" (fuera de alcance) frente a "Todo comando pasa por el servicio" (título). No dice si la ejecución local queda como respaldo. Obligaría a decidir el modo de fallback.
3. "http y mcp como adaptadores que el servicio enciende" frente a "projects/http y projects/mcp no existen". No dice dónde viven esos adaptadores. Obligaría a inventar la ubicación.
4. "un test corre code eval con una función sdk/*". No nombra la función. Obligaría a elegir una.
5. "Los componentes que leen System/getenv o user.dir". No los enumera. Obligaría a inventar el inventario.
6. "El protocolo admite respuesta en partes". No define formato ni marca de fin. Obligaría a diseñar el framing.

**DRY-RUN** (hipotético, sin ejecutar nada)
- **Lecturas:** la tarea; el diseño corte 4; la dependencia `task-base-y-project-service-en-la-jvm`; el código actual de serve, mcp, heartbeat, repl, `--stdin`, code eval y de los componentes que leen `System/getenv` o `user.dir`.
- **Cambios previstos:** crear la rama; extender el protocolo con respuesta en partes; hilo por conexión y turno único, con flujos y espera de code eval fuera; mover http y mcp a adaptadores que serve enciende; cliente que retransmite stdio; pasar entorno y `user.dir` por argumento; eliminar `projects/http` y `projects/mcp`.
- **Dependencias:** la tarea base debe estar completa.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, los tres tests de "Done When", y la evidencia de cierre (tests y commit).

**FUTURO**
- Decisiones humanas: el alcance del turno y la concurrencia (1), el fallback local (2), la ubicación de los adaptadores (3), la función `sdk/*` del test (4) y el inventario de componentes (5). El formato del framing (6) también requiere decisión, o un diseño que lo fije.
- Producto de un ejecutor: código, tests y commit en la rama. Después de eso, la tarea avanza en `ritual-execution`.
