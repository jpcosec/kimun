**REFORMULACION**
- **Propósito:** que un hecho o una regla no vigente en una fecha deje de contar o de juzgar, sin borrarlo, y que las consultas acepten «como estaba en» una fecha.
- **Resultado:** una función pura de vigencia (propiedades + fecha) en un componente dueño; filtrado previo del grafo de datos y de formas en `components/shacl`; marca con motivo y cuenta de hechos fuera en q, declare about/sharing, check, validate-shapes y operational-value; `declare add` resuelve o rechaza ids abreviados; ayuda y `docs/v2/06-superficies-y-cli.md` actualizados; tests de los casos 3a–3e y 1d–1f.
- **Repo:** kimun.
- **Límites:** no juzga por contexto ni resuelve choque (corte 4); no añade atributos de verdad o sentido (corte 5); no toca el esquema de la base ni el código de choque pendiente.

**AMBIGUEDADES**
1. «Las consultas y comprobaciones aceptan una fecha («como estaba en»)»: no se fija nombre de opción ni formato de fecha. Habría que inventar la sintaxis de la CLI.
2. «el componente dueño de las propiedades, kimun.proposition.properties o el que corresponda»: el dueño no está determinado.
3. «check sin nombre»: no se define qué comando es ni su alcance.
4. «la publicación en que kimun vio esa propiedad»: no se indica de dónde sale esa fecha ni si el modelo la guarda.
5. ««Vale mientras X» deja de valer cuando X deja de estar vigente o de decirse»: no se define cómo se evalúa X ni qué significa «deja de decirse».
6. «la ayuda (el «not yet» ... pasa a decir cuáles se leen»: el texto final no está especificado.
7. «la respuesta dice cuántos hechos quedaron fuera»: no hay formato ni lugar para el recuento.
8. «sobre una copia del ejemplo»: no se indica qué ejemplo.
9. «El componente command está cerca del tope de tamaño del lint»: el límite no está cuantificado.
10. «los casos 3a a 3e y 1d a 1f»: están en `metodologia.clj`, que no viene en el input; no puedo verificarlos.

**DRY-RUN** (hipotético, sin ejecutar nada)
- **Lecturas:** referencias del TaskDoc; draft §3, §4 pasos 1 y 3, §4.3 ejemplo 3; `metodologia.clj`; README del plan; `docs/v2/06-superficies-y-cli.md`; `kimun.proposition.properties`; `components/shacl`; componente command.
- **Cambios previstos:** tests primero con los casos de vigencia; función pura de vigencia; filtro previo en `components/shacl`; opción de fecha en los comandos listados; resolución de id abreviado en `declare add`; ayuda y documentación.
- **Dependencias:** las propiedades `owl/deprecated`, `prov/invalidatedAtTime`, `kimun/validWhile` y `dcterms/isReplacedBy` ya escribibles (corte 2); una fuente fiable de la fecha de publicación.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados; `bb lint`; sobre la copia del ejemplo, deprecar la regla de QA debe hacer que check la excluya con motivo; la consulta con fecha anterior debe devolverla; `declare add` con id abreviado debe escribir el id entero o rechazar.

**FUTURO**
- Un ejecutor escribe tests e implementación cuando se resuelvan las ambigüedades 1 a 5.
- Un humano decide la sintaxis de la opción de fecha, el dueño del componente y la fuente de la fecha de publicación.
- Un humano decide si «deja de decirse» se evalúa automáticamente o por declaración.
