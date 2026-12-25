## REFORMULACION

- **Propósito:** que workspace y session sean dueños exclusivos de su estado interno. Hoy base service, project-session, journal, session-command, project-writer y doctor leen o escriben ese estado directamente.
- **Resultado:** workspace ofrece la lectura de declare read con caché y la aplicación del resultado de agregar o quitar una declaración. El estado del servicio se separa del de workspace. Session ofrece funciones en lugar de exponer su mapa. Los consumidores migran a esas funciones, y workspace tiene tests que no requieren arrancar el servicio.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), arquitectura Polylith. Referencia: `docs/v2/19-polylith.md`.
- **Límites:** dentro, workspace, session, bases/service y las lecturas directas listadas. Fuera, bases/http, el guardado web, el protocolo del servicio, la partición de declaration o command, y cualquier cambio de comportamiento.

## AMBIGUEDADES

1. "el base sigue llamando a command, para no crear un ciclo": no dice qué funciones de command se usan ni qué firma tiene la aplicación de add/remove en workspace. Obligaría a inventar la interfaz.
2. "El estado propio del servicio (clientes activos, última actividad, turno) se separa del de workspace": no dice en qué componente vive ni quién lo posee. Obligaría a inventar la ubicación.
3. "session ofrece lo que hoy se saca de su mapa": no enumera las claves de `:state` y `:ctx` ni sus lecturas y escrituras. Obligaría a inventar el inventario.
4. "Tests en workspace de lo que hoy solo se prueba arrancando el servicio": no identifica qué casos. Obligaría a elegir la cobertura.
5. Done When pide "la suite completa", pero Validation solo lista cuatro comandos. No se sabe si la suite completa es `scripts/test_jvm.sh` u otra cosa.
6. Done When menciona "poly check" y Validation lista `scripts/check_poly.sh`. No queda claro si son el mismo comando.
7. Done When exige que "Ningún archivo fuera de workspace nombra las claves", pero Scope excluye "bases/http y el guardado web". No dice si esos archivos deben cumplir o quedan exentos.
8. Done When exige que "las respuestas de declare read, add y remove no cambian", pero no define la línea base contra la que comparar.

## DRY-RUN

- **Lecturas (hipotéticas):** la propia tarea, `docs/v2/19-polylith.md`, workspace, session, bases/service, los cinco consumidores y las firmas de command.
- **Cambios previstos:** en workspace, una función de lectura de declare read con caché y funciones de aplicación de add/remove. En bases/service, un estado propio separado con las llamadas a command intactas. En session, funciones que sustituyan los accesos a `:state` y `:ctx`. En los consumidores, reemplazo de accesos directos por esas funciones. Tests nuevos en workspace.
- **Dependencias:** command como dependencia de bases/service. Workspace y session deben existir antes que sus consumidores.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`. Búsqueda de las claves de estado fuera de sus dueños. Comparación de respuestas de declare read, add y remove antes y después del cambio.

## FUTURO

- Un nodo de diseño debe fijar las firmas concretas de las funciones de workspace y session.
- Un humano debe decidir el dueño y la ubicación del estado del servicio.
- Un humano debe decidir si bases/http cumple el criterio de Done When pese a estar fuera de scope.
- Un humano debe aclarar qué comando es "la suite completa".
- Un ejecutor futuro realiza la implementación y las validaciones.
