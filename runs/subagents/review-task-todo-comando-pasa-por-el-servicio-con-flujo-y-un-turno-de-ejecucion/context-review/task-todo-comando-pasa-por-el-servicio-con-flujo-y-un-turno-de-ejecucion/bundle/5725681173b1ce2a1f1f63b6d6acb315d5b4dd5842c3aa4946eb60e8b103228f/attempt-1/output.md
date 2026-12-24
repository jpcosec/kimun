**REFORMULACION**
- **Propósito:** que serve, mcp, heartbeat, repl, `--stdin` y code eval entren por el socket del servicio, sin abrir otra copia de kimun.
- **Resultado:** protocolo del servicio con respuesta en partes; base service con un hilo por conexión y un solo turno de ejecución; http y mcp como adaptadores que serve enciende; cliente que retransmite stdio; projects. Los flujos y la espera de code eval quedan fuera del turno. `projects/http` y `projects/mcp` dejan de existir.
- **Repo:** kimun, rama `refactor/servicio-flujo`.
- **Límites:** no cambiar rutas, herramientas ni opciones; no hacer lecturas concurrentes; no quitar la ejecución local. Depende de `task-base-y-project-service-en-la-jvm`.

**AMBIGUEDADES**
1. Cita: "los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra". El input solo trae el TaskDoc (`pills: []`, `atoms: []`, `files: []`). Obligaría a inventar los rituales y los archivos.
2. Cita: "diseno-servicio-y-cli.md, corte 4". El documento no se entrega, así que no puedo verificar qué dice el corte 4.
3. Cita: "un solo turno de ejecución" y "los flujos y la espera de code eval quedan fuera del turno". No define qué es un turno ni qué flujos quedan fuera. Obligaría a inventar el modelo de concurrencia.
4. Cita: "otro hace dos peticiones a la vez" frente a "Fuera: … lecturas concurrentes". No se sabe si dos peticiones simultáneas se aceptan o se serializan.
5. Cita: "Los componentes que leen System/getenv o user.dir". No se nombra ninguno.
6. Cita: "El protocolo admite respuesta en partes". No se define el formato.
7. Cita: "una función sdk/*". No se indica cuál usa el test.
8. Cita: "projects/http y projects/mcp no existen" frente a "http y mcp como adaptadores". No queda claro dónde viven los adaptadores después.
9. Cita: "depends_on: task-base-y-project-service-en-la-jvm". Su estado no se entrega. Si no está cerrado, el encargo no es ejecutable.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc; el diseño de corte 4; el código de serve, mcp, heartbeat, repl, `--stdin` y code eval; `projects/http` y `projects/mcp`; el estado de la tarea dependiente.
- **Cambios previstos:** protocolo con respuesta en partes; base service con hilo por conexión y turno único; adaptadores http y mcp encendidos por serve; cliente de stdio; paso por argumento de entorno y `user.dir`; eliminación de los dos projects; commits en la rama indicada.
- **Dependencias:** la tarea base de la JVM cerrada.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y los tres tests de "Done When" (code eval con `sdk/*` sin bloqueo; dos peticiones simultáneas; mcp y serve por socket). Evidencia de cierre: tests y commit.

**FUTURO**
- Un humano decide qué es un turno y la semántica de concurrencia (ambigüedades 3 y 4).
- Un humano decide dónde viven los adaptadores tras borrar los projects (8).
- Otro nodo debe entregar el corte 4, el estado de la dependencia y los rituales, pills, átomos y archivos que el bundle dice incluir.
