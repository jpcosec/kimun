REFORMULACION

- Propósito: reducir el contrato de las interfaces de los bricks de kimun a lo que otro brick, script o paquete realmente usa, eliminando código muerto y evitando su regreso mediante una regla en bb arch.
- Resultado esperado: cada interface expone solo símbolos usados fuera de su brick; el código que solo sostenía lo sobrante se borra; las carpetas de fixtures de mcp, pdf y typed-document se mueven; poly check sin avisos; reporte por brick de lo eliminado y de las excepciones con razón.
- Repo: kimun (Polylith, Clojure/bb).
- Límites: excluye session, declaration y project-session (otra tarea), el contrato público de paquetes y document-model (spec 16). Validaciones: scripts/test_jvm.sh, bb test, bb lint, bb arch, clojure -M:poly check.

AMBIGUEDADES

1. "Cada interface expone solo lo que se usa fuera de su brick" — no define si "usar" incluye usos solo en tests del propio brick, ni cómo tratar símbolos usados por el propio brick vía resolución dinámica. Cita: "Lo que solo usa el propio brick sale de la interface y sus tests llaman a la implementación." Obligaría a inventar la política para tests del brick.
2. "una lista corta y razonada de excepciones" — no fija el tamaño ni el criterio de admisión de excepciones. Cita: "con una lista corta y razonada de excepciones". Obligaría a decidir qué excepciones son válidas.
3. "Lo que no usa nadie se borra, con lo que solo existía para eso" — no precisa hasta dónde llega la eliminación en cascada (helpers, schemas, specs). Cita: "con lo que solo existía para eso". Obligaría a inventar el alcance del borrado.
4. "un chequeo en scripts que impida que vuelva" — "chequeo en scripts" es ambiguo: no dice si es bb arch, un script nuevo o ambos. Cita: "un chequeo en scripts que impida que vuelva" frente a "agregar a bb arch la regla". Obligaría a elegir el mecanismo.
5. "los trabaja otra tarea" — la tarea referenciada no está identificada. Cita: "(los trabaja otra tarea)". Obligaría a asumir su estado y coordinación.
6. Fuera de alcance vs. "todos los bricks": la regla de bb arch aplica a todos o solo a los excluidos. Cita: "todos los bricks salvo session, declaration y project-session". Ambigüedad sobre si la regla nueva también excluye esos tres.

DRY-RUN (hipotético, sin ejecutar)

- Lecturas: inventario de definiciones públicas de cada interface de los bricks en alcance; búsqueda de referencias (requires con alias y :refer, símbolos citados, resolución dinámica, strings, sci, scripts, resources, paquetes); estado de fixtures en mcp, pdf y typed-document; configuración de bb arch y del aviso de poly check.
- Cambios previstos: recortar definiciones sin uso externo en interfaces; borrar implementaciones y tests huérfanos; mover fixtures fuera del namespace; añadir la regla en bb arch con lista de excepciones; generar reporte por brick.
- Dependencias: resolver ambigüedades 1 a 6; coordinar con la tarea de session, declaration y project-session para no tocar sus bricks; contar con JVM disponible para scripts/test_jvm.sh.
- Validaciones futuras: scripts/test_jvm.sh, bb test, bb lint, bb arch (debe fallar al añadir una función de interface sin uso y pasar sin ella), clojure -M:poly check sin avisos.

FUTURO

- Decidir la lista definitiva de excepciones y su justificación (decisión humana).
- Decidir si la regla de bb arch aplica también a session, declaration y project-session tras su tarea.
- Producir el inventario exacto de los 116 candidatos y su confirmación (lo hace un ejecutor).
- Redactar el reporte final por brick (lo produce el ejecutor).
