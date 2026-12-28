## REFORMULACION

- **Propósito:** que la batería de lenguajes de kimun mida SHACL y OWL RL en los niveles 1 y 2, con casos mínimos del borrador docs/v2/drafts/bateria-lenguajes-formales.md (§4.4 y §4.5) y los oráculos pyshacl, owlrl y rdflib.
- **Resultado:** cuatro filas con passed o failed y su detalle. El resumen baja de 24 a 20 untested. Cada nivel nuevo tiene un control negativo que falla cuando debe.
- **Repo:** kimun.
- **Límites:** dentro, los casos en resources/kimun/battery/, sus comprobaciones en components/language-battery y los tests. Fuera, el nivel 3, la compilación a consultas del motor, corregir los hallazgos (solo se informan), otros formalismos y cambios en los casos de RDF, SKOS o SPARQL.

## AMBIGUEDADES

1. "con el control de mundo abierto del borrador": el input no describe ese control. Para implementarlo habría que inventar su forma.
2. "mismo reporte de validación de pyshacl sobre lo que vuelve": no dice si "mismo" significa reporte completo, campo `conforms` o focus nodes. Habría que elegir el criterio de equivalencia.
3. "cada nivel nuevo tiene un control negativo": no dice cuántos controles hay ni cuál corresponde al nivel 1. El único ejemplo ("una vuelta que pierde una restricción…") es del nivel 2.
4. "si cambian los números que citan": no se sabe qué números ni si cambian, así que no se puede decidir si se toca docs/v2/06-superficies-y-cli.md.
5. "el caso mínimo que el borrador … define en §4.4 y §4.5": el contenido de esos casos no viaja en el input. Habría que inventar las formas y los axiomas concretos.
6. "ya compila los vocabularios vocab.sh y vocab.owl": es una afirmación de estado que no puedo verificar. Si es falsa, el encargo no es "solo escribir el caso".

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** §2, §4.4, §4.5 y §8 del borrador; los casos de RDF y SKOS en components/language-battery y resources/kimun/battery/; las referencias del frontmatter.
- **Cambios previstos:** nuevos casos SHACL y OWL RL de niveles 1 y 2 en resources/kimun/battery/; sus comprobaciones en components/language-battery; un test negativo por nivel (quitar una restricción de forma o un axioma debe hacer fallar el nivel 2); posible ajuste de docs/v2/06 y de la ayuda CLI.
- **Dependencias:** vocab.sh y vocab.owl compilados; pyshacl, owlrl y rdflib disponibles.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados en Validation; `bb lint`; comprobar que el resumen de languages muestra 20 untested.

## FUTURO

- Un humano o el nodo de diseño debe fijar el criterio de equivalencia del reporte y la definición del control de mundo abierto, si el borrador no los fija.
- Los casos concretos de formas y axiomas los produce el ejecutor a partir del borrador.
- Los hallazgos en failed se tratan en otra tarea, porque están fuera de scope.
- Un humano decide si el nivel 3 queda DELEGATED y con qué razón.
- Un humano decide si los cambios de números en docs/v2/06 se hacen en esta tarea.
