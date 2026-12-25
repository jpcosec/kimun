## REFORMULACION

- **Propósito:** que http deje de calcular datos en las vistas schema, graph, lint y ast, y solo los traduzca a respuestas. Según el encargo, la lógica debe vivir en componentes de Polylith para poder reutilizarla y probarla sin levantar el servidor.
- **Resultado:** `views.cljc` no recorre proyecciones, no lee archivos y no arma problemas. Las respuestas de /schema, /graph, /lint y /ast son idénticas a las anteriores sobre un mismo proyecto.
- **Repo:** no aparece en el input de forma explícita. El directorio de trabajo indica `kimun`.
- **Límites:** dentro, `bases/http` (views y parte de routes), document-fields y doctor, con sus tests. Fuera, rutas, forma y códigos de respuesta, seguridad del servidor, guardado, y exponer datos en CLI o MCP.

## AMBIGUEDADES

1. Cita: «views y lo de routes que esté en el mismo caso». Obligaría a inventar qué rutas entran en ese caso.
2. Cita: «mover solo lo que sea lógica, no traducción». No define dónde termina la traducción y empieza la lógica, así que habría que decidirlo a criterio.
3. Cita: «Los datos de esas vistas los da un componente». No dice qué componente recibe cada dato ni si hay que crear uno nuevo.
4. Cita: «1) document-fields da los modelos declarados… 2) doctor da los problemas». No indica si esas APIs ya existen o hay que crearlas.
5. Cita: «sobre un mismo proyecto». No especifica qué proyecto usar como referencia ni cómo comparar las respuestas antes y después.
6. Cita: «los tests que hoy prueban datos por la red». No identifica cuáles son.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** `bases/http/views.cljc`, las rutas de routes, las APIs de document-fields y doctor, sus tests, y `docs/v2/19-polylith.md`.
- **Cambios previstos:** mover recorrido de proyecciones, extracción de campos y armado de problemas a los componentes. Las vistas quedan como llamada más envoltorio de respuesta. Los tests de datos pasan a los componentes y en http quedan los de forma de respuesta.
- **Dependencias:** `depends_on` está vacío, pero doctor depende de anclas y links, y las vistas dependen de document-fields. Ese orden no está declarado.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, y comparación de respuestas antes y después sobre el mismo proyecto.

## FUTURO

- Un humano debe decider qué componente o componentes alojan cada dato.
- Un humano debe fijar el criterio para incluir rutas de routes y el proyecto de referencia para la equivalencia.
- Un nodo ejecutor debe implementar los cambios, mover los tests y producir la evidencia de cierre (tests y commit).
