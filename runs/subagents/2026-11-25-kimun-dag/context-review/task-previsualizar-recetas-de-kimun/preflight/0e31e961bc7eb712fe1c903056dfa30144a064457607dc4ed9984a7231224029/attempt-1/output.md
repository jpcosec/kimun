## REFORMULACION
El ejecutor debe entregar una previsualización verificable de las recetas de Kimun, reutilizando la evaluación Clojure ya existente del generador. El resultado esperado es el texto de las recetas devuelto por una “ruta de salida”, sin escribir archivos ni alterar el árbol de trabajo. Repo implícito: `/mnt/ssd/proyectos/kimun`. Límites: no crear/modificar archivos, no reimplementar el generador, conservar evidencia de comparación de bytes contra la generación efectiva y demostrar que el árbol queda intacto. Es una tarea ejecutable (`task.code`), no un agregado.

## AMBIGUEDADES
1. “Reusar evaluación Clojure del generador”: no se identifica generador, namespace, función ni comando. Obligaría a inventar el punto de entrada.
2. “devolver el texto por ruta de salida”: no queda claro si “ruta” es stdout, un argumento CLI, una ruta de archivo lógica o un canal. Obligaría a inventar el contrato de salida.
3. “Previsualizar recetas de Kimun”: no se especifican qué recetas, entradas, parámetros ni formato esperado. Obligaría a inventar el conjunto de prueba y la representación.
4. “Comparar bytes con generación efectiva”: no se define la generación de referencia ni cómo obtenerla sin escribir archivos. Obligaría a inventar el baseline y el método de comparación.
5. “verificar árbol de trabajo intacto”: no se indica comando, alcance ni criterio de limpieza. Obligaría a inventar el mecanismo de verificación.

## DRY-RUN
Lecturas hipotéticas: TaskDoc, código Clojure del generador, tests/fixtures de recetas y estado del repo. Cambios previstos: añadir o ajustar una ruta de previsualización que invoque el generador y retorne texto sin persistencia. Dependencias: runtime Clojure, generador existente y contrato de salida. Validaciones futuras: comparar bytes contra generación efectiva, comprobar salida esperada y verificar árbol intacto. No se ejecuta nada.

## FUTURO
Un ejecutor producirá la implementación y la evidencia de validación. Un humano aprobará el cierre tras revisar que se cumplan los criterios.
