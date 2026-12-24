## REFORMULACION

- **Propósito:** separar la CLI de la lógica de dominio. La CLI solo localiza el proyecto, habla con el servicio e imprime; el release empaqueta el servicio.
- **Resultado:** `projects/cli` sin componentes de dominio. El release arma el jar desde `projects/service`. El paquete exige Java y, sin servicio, la CLI devuelve un error tipado con su causa. El test del paquete instala el release en una carpeta temporal y ejecuta un comando contra su servicio.
- **Repo:** kimun, rama `refactor/cli-cliente`. Superficie: `bases/cli`, `projects/cli`, release, instalador y `docs/v2/08-distribucion.md`.
- **Límites:** no incluir Java dentro del paquete; no volver a bb. El diseño de referencia es `docs/v2/drafts/diseno-servicio-y-cli.md` (corte 5), que no llega en este input.

## AMBIGUEDADES

1. "con los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra": solo llega el TaskDoc. Están `pills: []` y `atoms: []`, y no hay rituales ni archivos. Obligaría a inventar el contenido del diseño y de los rituales.
2. "Los tests y el cliente Python usan un KIMUN_RESIDENT_DIR propio": no dice qué valor tiene ni cómo se genera "propio". Obligaría a inventar la convención.
3. "sin servicio, error tipado con la causa" y "sin Java, el error lo dice": no define tipos, códigos ni texto.
4. "Se borra la ejecución local, KIMUN_NO_RESIDENT y el uberjar de bb": no aclara si la CLI queda sin ningún modo de funcionar sin servicio, ni si el uberjar tiene otros consumidores.
5. "Validation: bb lint / bb test" frente a "fuera: volver a bb": no dice si bb sigue como herramienta de tareas aunque deje de ser runtime.
6. "projects/cli no incluye componentes del dominio": no enumera qué cuenta como dominio.
7. "el release arma el jar desde projects/service": no fija nombre, versión ni mecanismo del instalador.
8. "scripts/test_jvm.sh": no consta que exista ni qué ejecuta.
9. "depends_on task-todo-comando-…": su estado no está en el input, así que no se sabe si puede empezar.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** el TaskDoc; `docs/v2/drafts/diseno-servicio-y-cli.md` (corte 5); `docs/v2/08-distribucion.md`; el código de `bases/cli`, `projects/cli`, el release y el instalador.
- **Cambios previstos:** retirar la ejecución local, `KIMUN_NO_RESIDENT` y el uberjar de bb. Reducir la CLI a localizar el proyecto, llamar al servicio e imprimir. Añadir el error tipado cuando falta el servicio o Java. Hacer que el release construya el jar desde `projects/service`. Actualizar `docs/v2/08-distribucion.md`.
- **Dependencias:** la tarea de `depends_on` cerrada; `projects/service` disponible para el release.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y un test que instale el release en un directorio temporal, ejecute un comando contra el servicio y cubra el caso sin Java.

## FUTURO

- Estado de la tarea de la que depende: lo produce otro nodo.
- Contenido del corte 5 del diseño: lo produce el nodo de diseño o lo decide un humano.
- Si bb sigue como herramienta de tareas: decisión humana (JP).
- Implementación en `refactor/cli-cliente` y evidencia de cierre (tests y commit): lo produce el ejecutor.
