## REFORMULACION

- **Propósito:** que la CLI de kimun sea solo cliente del servicio JVM, y que el release y el instalador empaqueten el jar del servicio y exijan Java.
- **Resultado:** `projects/cli` sin componentes del dominio. El paquete instalado ejecuta un comando contra su servicio. Sin servicio o sin Java, el error indica la causa.
- **Repo:** kimun, rama `refactor/cli-cliente`. Afecta `bases/cli`, `projects/cli`, release, instalador y `docs/v2/08-distribucion.md`.
- **Límites:** no incluir Java en el paquete; no volver a bb; depende de `task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion`.

## AMBIGUEDADES

1. «bases delgadas y un project por lo que se despliega»: no define qué cuenta como "delgada" ni qué componentes se mueven. Obliga a inventar el criterio de corte.
2. «sin servicio, error tipado con la causa»: no fija el tipo ni su forma. Obliga a inventar el contrato de error.
3. «un KIMUN_RESIDENT_DIR propio»: no indica cómo se genera el directorio ni dónde está. Obliga a inventarlo.
4. «cierran su servicio»: no indica el mecanismo de parada. Obliga a elegirlo.
5. «exige Java»: no fija versión mínima. Obliga a inventar un valor.
6. «corte 5» del diseño: el contenido del corte no está en el input. Obliga a suponer el alcance.
7. «el test del paquete instala el release»: no indica formato ni plataforma del instalador.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** la tarea, `docs/v2/drafts/diseno-servicio-y-cli.md` (corte 5), `docs/v2/08-distribucion.md`, `bases/cli`, `projects/cli`, `projects/service`, `bb.edn`, `scripts/`, instalador y release.
- **Cambios previstos:** eliminar la ejecución local, `KIMUN_NO_RESIDENT` y el uberjar de bb; añadir el error tipado cuando no hay servicio; hacer que el release construya el jar desde `projects/service`; que los tests y el cliente Python usen un `KIMUN_RESIDENT_DIR` temporal y paren su servicio; actualizar `08-distribucion.md`.
- **Dependencias:** la tarea de `depends_on` debe estar cerrada.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, una instalación en carpeta temporal que ejecute un comando contra el servicio, y una comprobación del error sin Java.

## FUTURO

- Un ejecutor futuro implementa los cambios en la rama y produce los artefactos de cierre (tests y commit).
- Un humano revisa el resultado y decide el merge.
- Si la tarea dependiente no ha producido el servicio, este nodo no puede avanzar.
