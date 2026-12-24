## REFORMULACION

- **Propósito:** que `kimun.declaration` conserve la `:reason` y el `:replaces` de una proposición repetida, y la `:run` de cada hook, para poder ser el único evaluador junto con `session`.
- **Resultado:** cada repetición guarda su nota en `:also-at`; `hook-fns` devuelve `{nombre función}` desde `read-project`; el caso de `:reason` repetida pasa a la entrada común del test de paridad.
- **Repo:** kimun, rama `refactor/evaluador-unico`, componente `declaration`.
- **Límites:** no se modifican `session`, las consultas durante la carga, la procedencia del ns ni las funciones auxiliares importadas. La `:spec` del hook no recibe `:run`.
- **No disponible en el input:** los rituales del Board, las pills (`pills: []`), los átomos (`atoms: []`) y el documento `docs/v2/drafts/analisis-declaraciones-y-lectores-db.md`.

## AMBIGUEDADES

1. «agrega la nota de la forma (:reason, :replaces) a la entrada de :also-at»: no se define la estructura ni las claves de la nota. Habría que inventarlas.
2. «igual que command-handlers»: el input no describe ese patrón, así que no se sabe qué forma debe tener `hook-fns`.
3. «evaluate-file lo pone en la metadata del resultado»: no se indica la clave de metadata.
4. «Los dos evaluadores dan la misma :also-at»: no se identifica el segundo evaluador. El alcance excluye `session`, pero la comparación parece requerirlo.
5. «parity_test.cljc» y «un test llama a la función de un hook»: no se da la ruta del test de paridad ni la ubicación del test nuevo. Validation solo nombra namespaces.

## DRY-RUN

Hipotéticamente, un ejecutor futuro haría lo siguiente, sin ejecutar nada ahora:

- **Lecturas:** `components/declaration/core.cljc`, `interface.cljc`, sus tests, el test de paridad, `command-handlers` como referencia y el documento de análisis citado.
- **Cambios previstos:** en `emit-nodes!`, añadir la nota a `:also-at`; en `def-hook!`, guardar `(:run spec)` en `:hook-fns` del estado del archivo; en `evaluate-file`, copiarlo a la metadata; exponer `hook-fns`; mover el caso de `:reason` repetida del test de paridad a la entrada común.
- **Dependencias:** la forma de la nota (ambigüedad 1), el patrón de `command-handlers` (2) y la clave de metadata (3).
- **Validaciones futuras:** `bb lint`; `bb test kimun.declaration kimun.project-session.parity-test`; `scripts/test_jvm.sh` con los mismos namespaces; un test que llame a una función de hook obtenida con `hook-fns`.

## FUTURO

- Un nodo ejecutor produce el diff en `declaration`, los tests nuevos y los resultados de validación.
- Un humano decide la forma de la nota, si `session` entra en el alcance, y la rama base de `refactor/evaluador-unico`.
- El cierre requiere la evidencia `tests` y `commit` indicada en el TaskDoc.
