**REFORMULACION**

- **Propósito:** que `kimun.declaration` conserve lo que hoy descarta (la `:reason` y el `:replaces` de una repetición, y la `:run` de los hooks), para que `session` pueda usar `declaration` como único evaluador.
- **Resultado:** cada repetición guarda `:reason` y `:replaces` en `:also-at`. `hook-fns` devuelve `{nombre función}` desde los resultados de `read-project`. La `:spec` del hook no cambia.
- **Repo:** `kimun`, componente `declaration` (`core.cljc`, `interface.cljc`, sus tests) y `parity_test.cljc`. Rama `refactor/evaluador-unico`.
- **Límites:** fuera `session`, las consultas durante la carga, la procedencia del ns y las funciones auxiliares importadas.

**AMBIGUEDADES**

1. "la función pública (hook-fns results) devuelve {nombre función}, igual que command-handlers". No se dice la firma ni la forma de retorno de `command-handlers`. Habría que inventar la forma exacta de `hook-fns`.
2. "evaluate-file lo pone en la metadata del resultado". No se nombra la clave de metadata. Habría que inventarla.
3. "emit-nodes! agrega la nota de la forma (:reason, :replaces)". No se define la estructura de la nota (mapa, vector, claves) ni qué ocurre si falta `:reason`. Habría que inventar el formato.
4. "Los dos evaluadores dan la misma :also-at". No se identifica cuáles son los dos evaluadores ni cómo los compara `parity_test.cljc`. Habría que inventar el par.
5. "un test llama a la función de un hook". No se indica si ese test vive en `components/declaration` o en el test de paridad, aunque ambos aparecen en Scope.

**DRY-RUN** (hipotético, sin ejecutar)

- **Lecturas:** la tarea, `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`, `core.cljc`, `interface.cljc`, `parity_test.cljc` y la implementación de `command-handlers`.
- **Cambios previstos:** `emit-nodes!` añade la nota `(:reason, :replaces)` a `:also-at`. `def-hook!` guarda `(:run spec)` en `:hook-fns` del estado del archivo. `evaluate-file` lo expone en metadata. `interface` publica `hook-fns`. El caso de paridad pasa a entrada común.
- **Dependencias:** la rama `refactor/evaluador-unico`. Ninguna en `session`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.declaration kimun.project-session.parity-test`; `scripts/test_jvm.sh` con los mismos namespaces; un test que llame a `hook-fns`.

**FUTURO**

- Un ejecutor implementa los cambios y produce el commit de cierre.
- Un humano decide si el criterio de "listo" se cumple tras las suites.
- Un humano decide cuándo `session` consume `hook-fns`, fuera de este alcance.
