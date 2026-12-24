## REFORMULACION

- **Propósito:** Retirar las capas y anillos entre bricks de kimun, de modo que Polylith (`poly check`) sea la única fuente de verdad para interfaces y ciclos.
- **Resultado:** Ningún archivo vigente declara capas ni anillos entre bricks, y el jar construido responde `--version`.
- **Repo:** kimun, rama `feat/sin-capas`, creada sobre la de `task-poly-test-repl-de-development-y-poly-check-en-ci`.
- **Límites:** Fuera quedan los `pkg.edn` de los consumidores de kimun y partir bricks. Los `pkg.edn` de paquetes de datos no cambian. Los borradores no se tocan.

## AMBIGUEDADES

1. "Se borran todos los brick.edn (también pods y adapters)" contradice el Scope, que solo menciona "brick.edn de components y bases". Obligaría a decidir si pods y adapters entran.
2. "y kimun.pkg.brick, que solo los leía" no indica dónde está ese archivo. Obligaría a buscarlo sin referencia.
3. "los tests que arman un classpath a mano" no identifica qué tests son. Obligaría a adivinar el alcance.
4. "queda solo lo que poly no cubre" no enumera qué cubre poly. Obligaría a decidir el conjunto de reglas que sobreviven.
5. "tamaño" en check_code.clj no define umbral ni unidad. Obligaría a inventar el límite.
6. "la parte del kernel" de `formal/lean/Kimun/Rings.lean` no define el criterio de corte. Obligaría a inventar la separación.
7. "principios (solo la columna de cómo se cumple)" no nombra el archivo ni la estructura de la columna.
8. "suite completa en la JVM" no indica el comando ni el entrypoint.
9. "`bb jar`" y "`--version`" no confirman que el comando exista ni el flag en el CLI actual.
10. "rituales del Board", pills y átomos se mencionan en el encargo, pero el input no contiene ninguno (`pills: []`, `atoms: []`).

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `scripts/check_rings.clj`, `scripts/poly_move.clj`, `scripts/project_paths.clj`, `bb.edn`, `projects/kimun/deps.edn`, `kimun/architecture.clj`, `formal/lean/Kimun/Rings.lean`, `docs/v2/03-estandares-de-codigo.md`, `docs/v2/19-polylith.md`, README y AGENTS.md. Además, los `brick.edn` y los consumidores de `kimun.pkg.brick`.
- **Cambios previstos:** crear `scripts/check_code.clj`; borrar `check_rings.clj`, `poly_move.clj` y los `brick.edn`; reescribir `project_paths.clj` desde `projects/kimun/deps.edn`; ajustar `architecture.clj`, `bb arch` y la cobertura; recortar `Rings.lean`; actualizar los docs vigentes.
- **Dependencias:** la tarea padre `task-poly-test-repl-de-development-y-poly-check-en-ci` debe estar cerrada.
- **Validaciones futuras:** `poly check`, `bb lint`, `bb test`, suite completa en la JVM, `bb jar` y `--version` sobre el jar resultante.

## FUTURO

- Un humano decide si pods y adapters se incluyen en el borrado de `brick.edn`.
- Un humano decide los umbrales de `check_code.clj` (tamaño y criterio de bricks puros).
- Un humano decide la línea de corte del kernel en `Rings.lean`.
- Un nodo ejecutor implementa los cambios una vez resueltas las ambigüedades.
