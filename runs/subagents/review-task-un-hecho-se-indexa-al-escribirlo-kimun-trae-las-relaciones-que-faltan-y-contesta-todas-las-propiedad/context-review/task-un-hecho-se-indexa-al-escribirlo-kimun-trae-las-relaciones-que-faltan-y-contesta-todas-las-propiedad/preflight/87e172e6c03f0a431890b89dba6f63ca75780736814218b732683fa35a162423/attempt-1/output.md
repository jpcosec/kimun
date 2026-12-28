**REFORMULACION**
- **Propósito:** que un hecho quede indexado al escribirse, con las relaciones de contexto que hoy faltan (corte 2 de docs/v2/drafts/diseno-contexto-como-propiedades.md).
- **Resultado:** cuatro relaciones nuevas en un vocabulario propio (canal, vale mientras, pesa más que, es absoluta); una ayuda que indica con qué relación existente se escriben las demás; `kimun declare about --proposition ID` y `declare about CONTEXTO`, que contestan las propiedades con su autor; y una consulta que devuelve los hechos que comparten un conjunto de propiedades.
- **Repo:** kimun.
- **Límites:** no cambiar identificadores existentes; la vigencia no altera check, validate-shapes ni operational-value; no tratar choques como dato; no añadir atributos de sentido o verdad; si hace falta subir la versión del esquema, parar e informar.

**AMBIGUEDADES**
1. «canal, vale mientras, pesa más que, es absoluta» no define la semántica de ninguna. Habría que inventarla.
2. «con cuál relación ya existente se escribe cada una de las otras (…)» no nombra las relaciones existentes que deben usarse. Habría que inventar el mapeo.
3. «lenguaje de la fuente deducido de su tipo de archivo» no da la tabla de tipo de archivo a lenguaje.
4. «con su autor» / «quién la escribió» no dice de dónde sale el autor de una proposición nueva.
5. «cuándo se dijo es siempre la publicación en que kimun lo vio» no dice qué pasa si un hecho no tiene publicación.
6. «una consulta contesta…» no da nombre, sintaxis ni forma de salida.
7. «en resources/kimun/vocab o donde vivan los vocabularios propios» deja la ubicación sin decidir.
8. «el componente dueño» no identifica cuál es.
9. «la ayuda de primera pantalla dice cómo indexar un hecho» no define el texto ni el criterio de cumplimiento.
10. «Leer docs/v2/drafts/…§0 a §3» y «runs/research/…»: su contenido no está en el input, y la lista de lo que el hecho ya trae depende de ello.
11. «JP (2026-12-29, …)» es posterior a la fecha de hoy (2026-12-28).

**DRY-RUN** (hipotético, nada ejecutado)
- **Lecturas:** la tarea, los §0 a §3 del diseño, escribir.sh y su salida, el README de JP, kimun.out.report y el componente command.
- **Cambios previstos:** primero los tests; luego el vocabulario nuevo con etiqueta y comentario; `declare about` por ID y por CONTEXTO; la consulta por propiedades; el texto de ayuda; y docs/v2/06-superficies-y-cli.md.
- **Dependencias:** el componente command está en el tope de tamaño del lint; no subir el esquema.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados, `bb lint`, y comprobar que el ejemplo del README responde y que los identificadores previos no cambian.

**FUTURO**
- Otro nodo implementa vocabulario, comandos, consulta, ayuda, documentación y tests.
- Un humano decide la semántica de las cuatro relaciones nuevas y el mapeo a relaciones existentes, si no está en los docs referenciados.
- Un humano decide si el esquema necesita nueva versión (en ese caso se para).
- Un humano confirma la fecha de la cita de JP.
