## REFORMULACION
- **Propósito:** que graph-query sea la única forma de responder Datalog en kimun, porque hoy conviven dos caminos ("hoy hay dos formas de responder una consulta").
- **Resultado:** sesión, hooks, views, scxml, package-contract y la carga de declaraciones responden vía graph-query. Se borran el evaluador, sus índices y su test. parity_test pasa a resultados esperados escritos. docs/v2 se actualiza.
- **Repo:** kimun.
- **Límites:** no se borran EngineStore ni el motor en memoria. No se toca lo que se guarda en disco. No se decide si una declaración puede consultar al cargar.

## AMBIGUEDADES
1. "conservando lo que hoy se observa": no define la línea base. Habría que inventar qué comportamiento fijar como referencia.
2. "salvo las diferencias ya escritas en parity_test": no lista esas diferencias. Habría que inventar cuáles son aceptables.
3. "reapertura sin consulta no empeora": no fija métrica, umbral ni cifra de main. Habría que inventar el criterio.
4. "quedan en el diseño la primera consulta, la siguiente y la memoria del servicio": no indica en qué sección de docs/v2 ni con qué contenido. Habría que inventarlo.
5. "los projects que llevan esos bricks": no los enumera. Habría que inventar el conjunto afectado.
6. "Un proyecto que no consulta no carga la vista": no dice cómo detectar que un proyecto consulta.
7. Paso 3 ("creada solo si alguna declaración consulta") presupone la decisión que Scope deja abierta ("decisión abierta de JP"). Habría que elegir una de las dos.
8. "make-datalog-engine ... conserva su contrato": el contrato no está descrito.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas previstas:** kimun.query.datalog (evaluador, índices, test), parity_test, sesión (d-q, d-pull, q con :find, d-schema), hooks, views, scxml, package-contract, docs/v2/drafts/diseno-database-datomic.md.
- **Cambios previstos:** vista por sesión ligada a su db y cerrada con ella; función de consulta pasada a hooks, views y scxml; vista de staging condicional en la carga; make-datalog-engine sobre una vista; borrado de evaluador, índices y tests; parity_test con resultados escritos; docs/v2 actualizado; medición con el paquete.
- **Dependencias:** graph-query funcional; EngineStore permanece; decisión de JP pendiente.
- **Validaciones futuras:** scripts/test_jvm.sh, bb test, bb lint, clojure -M:poly check. Evidencia de cierre: tests y commit.

## FUTURO
- Decide JP si una declaración puede consultar durante la carga.
- Produce otro nodo o decide un humano qué resultados esperados fijar en parity_test y el criterio de "no empeora".
- Produce otro nodo el contenido del diseño (primera consulta, siguiente, memoria del servicio).
- Corte siguiente, fuera de esta tarea: borrar EngineStore y el motor en memoria.
