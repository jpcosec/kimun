## REFORMULACION

- **Propósito:** eliminar el evaluador Datalog propio de kimun. Para eso, Datomic debe responder d-q y d-pull con el contrato actual, sin ejecutar funciones arbitrarias y devolviendo ids, no números.
- **Resultado:** un brick graph-query que responde las consultas de kimun con Datomic, con el mismo resultado que el evaluador actual. Aplica una lista permitida antes de llamar a Datomic (en :where, not, or, :find y reglas de :in) y rechaza lo desconocido con error tipado.
- **Repo:** kimun (`/home/jp/proyectos/kimun`). Tarea `task.code` en estado draft.
- **Límites:** dentro, el brick, sus tests, los projects que lo llevan y el diseño. Fuera, la conexión de sesión, hooks, views, scxml, package-contract, el borrado del evaluador, EngineStore o el motor en memoria, y cualquier cambio en lo guardado en disco.

## AMBIGUEDADES

1. "lo desconocido se rechaza con error tipado" y "Errores :datalog/*": no hay catálogo de tipos ni de códigos. Habría que inventar la taxonomía de errores.
2. "las reglas que llegan por :in": no dice cómo se identifican ni validan los cuerpos de las reglas. Habría que inventar el criterio de inspección.
3. "los projects que lo llevan": no se nombran. Habría que adivinar qué projects se tocan.
4. "salvo diferencias escritas una por una en el test": no hay lista de diferencias conocidas. Habría que decidir cuáles son aceptables.
5. "todas las consultas del repo (tests, docs, resources y paquetes)": no define cómo extraerlas (literales, generadas, dentro de comentarios). Habría que inventar el extractor.
6. "Medido: primera consulta y consulta después de un cambio": sin método, unidad ni umbral. Habría que inventar la medición.
7. "puesta al día con las diferencias" y "cerrada con su dueño": no especifica el mecanismo de sincronización ni el ciclo de vida de la base :mem.
8. `docs/v2/drafts/diseno-database-datomic.md`: el documento de referencia está en draft y no se indica si es autoridad.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas previstas:** el diseño referenciado, el evaluador Datalog actual y su lista permitida, kimun-schema, los tests de consultas existentes y los projects de kimun.
- **Cambios previstos:** nuevo brick graph-query con base :mem por dueño, filtro de lista permitida previo a Datomic, traducción de ids, lookup refs, formas de :find y pull, reglas `subclass*` y `types/matches-term?` sobre `:term/ancestor`, y errores `:datalog/*`. Además, tests de equivalencia y de rechazo, y actualización de los projects que lo llevan.
- **Dependencias:** Datomic en versión estable, kimun-schema y acceso al evaluador actual para comparar.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb test`, `bb lint`, `clojure -M:poly check`; test de equivalencia sobre todas las consultas; test de rechazo de slurp, spit, eval, métodos Java y constructores en cada posición; medición de tiempos.

## FUTURO

- Decidir qué diferencias con el evaluador actual son aceptables.
- Aprobar la taxonomía final de errores `:datalog/*` y la lista permitida.
- Confirmar el alcance de los projects afectados.
- Decidir si el diseño en draft se promueve.
- Decidir cuándo se declara listo. Las suites verdes no bastan por sí solas.
