## REFORMULACION

- **Propósito:** que una pregunta mal escrita a kimun falle indicando el error, y que los nombres que kimun muestra en sus respuestas sirvan como entrada en las consultas.
- **Resultado:** seis cambios de comportamiento (clave desconocida en q, relación o atributo inexistente, `declare about --path` con término y rutas relativas sin duplicados, SPARQL con nombres coherentes y ejemplo en la ayuda, `search` sin resultados que apunta a grep) con tests que fallan antes del cambio.
- **Repo:** kimun (`/home/jp/proyectos/kimun`), tarea `task.code`, nodo `ritual-execution`.
- **Límites:** dentro, q y Datalog en eval, sparql, declare about, search, sus tests y docs/v2/06. Fuera, la búsqueda en el cuerpo de documentos y las declaraciones de deskops.

## AMBIGUEDADES

1. "Una relación o atributo que no existe se dice con parecidos, con la misma regla que graph". La regla de graph no está descrita en el input, así que hay que inventar el umbral de similitud. Además, graph no aparece en "Dentro".
2. "declare about --path cuenta también el término que es esa misma ruta, marcado como tal". No se define el formato de la marca.
3. "SPARQL acepta los nombres que muestra o muestra los que acepta". Son dos opciones y el input no elige una.
4. "la ayuda trae un ejemplo". No se indica qué consulta usar como ejemplo.
5. "Test que falle hoy por cada caso". No se dice dónde van los tests ni cuál es la lista exacta de casos, más allá de la prueba de uso citada.
6. "Cada caso de la prueba responde bien". No está claro si "la prueba" es la prueba de uso o un conjunto nuevo de tests.
7. "la duplicación de proposiciones de un documento" aparece en el diagnóstico, pero el plan solo la trata para declare about --path. No se sabe si q también debe corregirse.

## DRY-RUN

- **Lecturas previstas:** docs/v2/06-superficies-y-cli.md; el código de q, Datalog en eval, sparql, declare about y search; los tests existentes de esas superficies.
- **Cambios previstos:** primero, los tests que reproducen cada caso y fallan; después, mensajes de error que nombren las claves o relaciones válidas o parecidas; resolución de rutas relativas al directorio actual; deduplicación en declare about; alineación de nombres de SPARQL; ejemplo en la ayuda; mensaje hacia grep en search. Se actualizaría docs/v2/06.
- **Dependencias:** la regla de similitud de graph, que habría que localizar o confirmar.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, más la comprobación de que un nombre copiado de una respuesta funciona en eval, graph y sparql.

## FUTURO

- Un humano debe decidir si graph entra en el alcance.
- Un humano debe elegir la dirección de SPARQL (aceptar los nombres mostrados o mostrar los aceptados).
- Un humano debe fijar la lista definitiva de casos de prueba.
- Un ejecutor futuro debe redactar el texto de los mensajes de error y del apunte a grep.
