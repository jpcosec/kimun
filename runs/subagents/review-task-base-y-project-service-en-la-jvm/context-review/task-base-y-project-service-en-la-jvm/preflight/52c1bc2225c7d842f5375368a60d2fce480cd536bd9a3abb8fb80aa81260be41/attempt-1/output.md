**REFORMULACION**
- **Propósito:** llevar el proceso residente de kimun a la JVM como servicio, con una base `service` propia y un project que lo despliega.
- **Resultado:** la CLI lanza el servicio, le envía comandos y lo reemplaza si su build o versión de protocolo difiere. Un test cubre arranque, petición y parada; otro, reemplazo por build distinto; otro, que una escritura cortada no se ejecute dos veces.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), rama `refactor/base-service` sobre `main`.
- **Límites:** dentro, `bases/cli`, la base `service`, projects, el lanzador y sus tests. Fuera, hilos, flujo, serve, mcp, heartbeat, repl por socket, quitar la ejecución local y el release.

**AMBIGUEDADES**
1. "El cliente lanza java con el classpath o jar del project": el "o" no indica cuál usar. Obligaría a elegir el mecanismo de despliegue.
2. "ping trae versión de protocolo e identidad del build": "identidad del build" no se define (hash, versión, timestamp). Sin eso no se puede comparar.
3. "una escritura cortada no se ejecuta dos veces": no se dice qué es la "escritura" ni cómo se detecta un reintento. Obligaría a inventar el mecanismo de idempotencia.
4. "Una petición ya enviada que se corta da error tipado": el tipo de error no se nombra. Obligaría a inventar la jerarquía.
5. "resident sale de cli a bases/service (…, caché de sesión)": no está claro si la caché se mueve o se reescribe, ni qué es "ciclo de vida".
6. "Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, cortes 2 y 3": el contenido de esos cortes no está en el input; no se puede verificar qué prescriben.
7. "scripts/test_jvm.sh" y "bb test": no se indica en qué ficheros viven los tres tests de "Done When".

**DRY-RUN**
- **Lecturas previstas:** el documento de diseño (cortes 2 y 3), el árbol de `bases/cli`, el namespace resident, las heurísticas `stale-*` y `resident-misses-group?`, y la interfaz de command.
- **Cambios previstos:** crear `bases/service` con socket, candado y ciclo de vida; mover resident de cli a service; añadir el lanzador en cli con ping de versión e identidad; crear `projects/service`; retirar resident y las heurísticas de cli; escribir los tres tests.
- **Dependencias:** `task-los-comandos-salen-de-la-cli-a-un-componente-command` debe estar cerrada, porque service llama a la interfaz de command.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`.

**FUTURO**
- Un humano decide si el despliegue usa classpath o jar, y qué significa la identidad del build.
- Un humano fija la jerarquía de errores tipados y el mecanismo de idempotencia de escrituras.
- Un nodo ejecutor redacta el código y los tests una vez esas decisiones estén tomadas.
