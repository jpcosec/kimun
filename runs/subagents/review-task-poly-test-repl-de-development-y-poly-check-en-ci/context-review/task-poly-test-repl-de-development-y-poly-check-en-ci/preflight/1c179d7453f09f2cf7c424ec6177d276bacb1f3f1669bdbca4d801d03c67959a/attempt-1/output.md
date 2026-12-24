## REFORMULACION
- **Propósito:** llevar kimun a la JVM con Polylith. CI debe ejecutar `poly check` y la suite en la JVM, y en local `poly test` debe correr solo lo afectado por un cambio.
- **Resultado:** `kimun.test-util` pasa a ser el componente `test-util`, y los tests de `test/kimun/*_test.cljc` pasan a `projects/kimun/test`. `workspace.edn` usa `polylith-external-test-runner`. `development/src` expone un namespace de REPL. CI tiene un job nuevo que corre `poly check` y `scripts/test_jvm.sh`, y marca un tag `stable-*` si pasa en main. La documentación de `docs/v2/19-polylith.md` y `docs/operacion-agentes.md` queda actualizada.
- **Repo:** `kimun`, rama `feat/poly-test` sobre `main`.
- **Límites:** dentro, `.github/workflows/ci.yml`, `workspace.edn`, `projects/*/deps.edn`, `development/`, y los dos documentos. Fuera, borrar capas y anillos. Depende de `task-poly-ve-todos-los-bricks-y-cada-uno-declara-sus-librerias`.

## AMBIGUEDADES
1. "Fuera: borrar capas y anillos." No define qué son "capas" ni "anillos", ni qué queda prohibido borrar.
2. "mueve el tag stable-main" (Implementation Path) frente a "existe un tag stable-*" (Done When). No queda claro si el nombre del tag es `stable-main` o un patrón, ni si CI lo crea o lo mueve.
3. "scripts/test_jvm.sh". No aparece en el alcance y no se indica si ya existe o hay que crearlo.
4. "Los tests corren solo desde el project kimun, que lleva todos los bricks" frente a "un cambio en un brick corre solo sus tests y los de quienes dependen de él". No se explica cómo `poly test` selecciona tests por brick si la ejecución se hace solo desde kimun.
5. "clojure -M:poly test". No se indica qué alias `:poly` debe existir en qué `deps.edn`, ni la versión del `polylith-external-test-runner`.
6. "test/fixtures no se mueve" pero los tests movidos lo usarán. No se indica cómo resolver esa ruta desde `projects/kimun/test`.
7. "bb lint" figura en Validation, pero el objetivo es la JVM. No se dice si Babashka se conserva en la validación.
8. "docs/operacion-agentes.md dicen cómo usarlo". No se especifica el contenido esperado.

## DRY-RUN
Ejecución hipotética, sin ejecutar nada:
- **Lecturas:** `ci.yml`, `workspace.edn`, `projects/*/deps.edn`, `development/`, los dos docs, y la existencia de `scripts/test_jvm.sh`.
- **Cambios previstos:** crear la rama; mover `kimun.test-util` a `components/test-util`; mover los tests a `projects/kimun/test`; añadir `:test-util` a `:dev` y `:test`; configurar el corredor externo; añadir el namespace de REPL; añadir el job de CI; actualizar los docs.
- **Dependencias:** que la tarea previa de bricks esté cerrada, y que `scripts/test_jvm.sh` exista o se cree.
- **Validaciones futuras:** `poly check`, `poly test`, `bb lint` (pendiente de ambigüedad 7), y CI en verde en main con el tag.

## FUTURO
- Decidir si Babashka se conserva en la validación y en CI.
- Decidir el nombre exacto del tag y quién lo mueve.
- Decidir la estrategia de tests por brick, si `poly test` se ejecuta solo desde kimun.
- Decidir la versión del corredor externo.
- Decidir el alcance de "capas y anillos".
