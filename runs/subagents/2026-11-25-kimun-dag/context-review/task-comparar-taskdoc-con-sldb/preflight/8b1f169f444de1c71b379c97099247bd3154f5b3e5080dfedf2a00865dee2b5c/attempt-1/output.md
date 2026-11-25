## REFORMULACION

Propósito: comparar la representación TaskDoc con SLDB para detectar divergencias en `id`, `depends_on` y `current_node`. Resultado: evidencia persistida con conteos y diff por archivo, incluyendo campos ausentes, diferencias y errores de lectura. Repo: `/mnt/ssd/proyectos/kimun`, trabajando sobre `desk/tasks/` y el drawer citado. Límites: usar una copia fija del desk real (no el desk vivo); el alcance se restringe a esos tres campos; la tarea es `task.code` en estado `draft`, `current_node: ritual-execution`, y depende de `task-finish-wip-leer-readers-by-class`. No es un agregado: es una tarea ejecutable única.

## AMBIGUEDADES

1. "Usar una copia fija del desk real" — no se indica ruta, momento ni mecanismo de copia. Obligaría a inventar ubicación, inmutabilidad y si incluye `desk/drawer`.
2. "el lector Clojure" — no se nombra namespace, función de entrada ni forma de salida. Obligaría a inventar cómo se invoca y qué estructura devuelve.
3. "comparar ID, depends_on y current_node entre el lector Clojure y SLDB" — "SLDB" no se define (¿frontmatter `sldb`, índice de aristas, base generada?). Obligaría a inventar la fuente de verdad y su acceso.
4. "Guardar conteos y diff por archivo con campos ausentes, diferencias y errores de lectura" — sin ruta, formato ni criterio de "diferencia". Obligaría a inventar el artefacto y el esquema del informe.
5. "depends_on: - task-finish-wip-leer-readers-by-class" — no se declara qué salida concreta debe aportar. Obligaría a inventar el contrato de entrada.

## DRY-RUN

Lecturas: TaskDoc, drawer de origen, salida de la dependencia, código del lector Clojure, fuente SLDB y copia del desk. Cambios previstos: materializar copia fija; ejecutar comparación por archivo sobre `id`, `depends_on`, `current_node`; escribir informe con conteos, campos ausentes, diferencias y errores. Dependencias: cierre previo de `task-finish-wip-leer-readers-by-class` y disponibilidad del lector. Validaciones futuras: verificar que el informe cubra todos los archivos, que los conteos cuadren y que los errores de lectura queden registrados. Nada se ejecuta en este nodo.

## FUTURO

`task-finish-wip-leer-readers-by-class` debe entregar el lector Clojure operativo. Un humano decide ubicación de la copia fija, formato/destino de la evidencia y criterio de aceptación del diff.
