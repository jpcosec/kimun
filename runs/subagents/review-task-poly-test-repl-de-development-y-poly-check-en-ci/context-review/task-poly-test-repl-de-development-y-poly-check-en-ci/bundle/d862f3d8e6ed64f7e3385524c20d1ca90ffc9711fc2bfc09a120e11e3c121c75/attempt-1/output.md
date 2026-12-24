## REFORMULACION

- **Propósito:** mover kimun a la JVM con Polylith, verificado en CI y con pruebas incrementales en local.
- **Resultado:** CI ejecuta `poly check` y la suite en la JVM; un job de CI pone el tag `stable-*` si `main` pasa; `poly test` en local corre solo lo afectado por un cambio.
- **Repo:** kimun, rama `feat/poly-test` sobre `main`.
- **Límites:** dentro, `.github/workflows/ci.yml`, `workspace.edn`, `projects/*/deps.edn`, `development/`, `docs/v2/19-polylith.md` y `docs/operacion-agentes.md`. Los tests pasan a `projects/kimun/test`; `test/fixtures` no se mueve. Fuera, borrar capas y anillos.

## AMBIGUEDADES

1. «existe un tag stable-* puesto por CI» y «mueve el tag stable-main»: no fija el nombre exacto del tag ni si CI lo crea o lo mueve. Obligaría a inventar la convención.
2. «Fuera: borrar capas y anillos.»: no define qué son capas ni anillos. Obligaría a decidir el alcance del borrado.
3. «entra en :dev y en el alias :test de los projects»: no dice qué projects. Puede ser `projects/*` o solo `projects/kimun`.
4. «polylith-external-test-runner»: no indica coordenada ni versión. Obligaría a fijarla.
5. «development/src trae un namespace para abrir el REPL»: no dice nombre ni contenido, ni qué definen los alias `:dev` y `:test`.
6. «scripts/test_jvm.sh»: no indica si existe ni qué ejecuta.
7. «bb lint» en Validation frente a «clojure -M:poly test»: no dice si `bb lint` sigue siendo obligatorio tras migrar a la JVM.
8. «poly test es para correr lo afectado en local»: no dice cómo se determina lo afectado (`poly test` con `:since`, diff de git u otro método).

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** el TaskDoc, `workspace.edn`, `ci.yml`, `projects/*/deps.edn`, `development/`, los dos docs, `test/kimun/*_test.cljc` y `kimun.test-util`.
- **Cambios previstos:** crear `feat/poly-test` desde `main`; convertir `kimun.test-util` en el componente `test-util`; mover los tests a `projects/kimun/test`; ajustar `workspace.edn` al runner externo; añadir el namespace en `development/src`; añadir el job de CI con `poly check` y `scripts/test_jvm.sh`; actualizar los docs.
- **Dependencias:** `task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias` debe estar cumplida.
- **Validaciones futuras:** `poly check`, `clojure -M:poly test`, `bb lint`, CI en verde en `main`; cierre con evidencia `tests` y `commit`.

## FUTURO

- Decidir la convención del tag `stable-*` y quién lo mueve. Es decisión humana.
- Decidir si `bb lint` permanece tras la migración.
- Definir qué significan «capas y anillos» y su alcance de borrado.
- Fijar la versión de `polylith-external-test-runner`.
- Lo que produce otro nodo: la tarea previa que declara las librerías de cada brick, y la ejecución del ritual del nodo actual.
