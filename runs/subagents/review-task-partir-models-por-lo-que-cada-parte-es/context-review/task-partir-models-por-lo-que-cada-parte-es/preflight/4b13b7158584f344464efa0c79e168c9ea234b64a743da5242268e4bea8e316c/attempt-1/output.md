## REFORMULACION

- **Propósito:** dejar de mezclar plantilla, lectura y escritura en `components/models`, repartiendo cada grupo en un componente cuyo nombre diga qué es.
- **Resultado:** `components/models` desaparece. Cada namespace pasa a su destino según la tabla del encargo (marker, recipe, descriptor, compile y edit a template; selector, selector_cst y capture a selector; etc.), con sus tests y referencias actualizados. Sin alias de compatibilidad y sin cambio de comportamiento.
- **Repo:** `/home/jp/proyectos/kimun`, rama `refactor/partir-models` sobre `main`. Referencias en código, scripts, projects y docs vigentes.
- **Límites:** no tocar runs, desk, docs/v2/drafts ni bitacora.md. Hecho cuando `components/models` no existe y ningún componente resultante tiene más de dos interfaces.

## AMBIGUEDADES

1. "Una interface es un namespace kimun.<brick>.interface…": no dice si *brick* equivale a *componente*. Obligaría a inventar la correspondencia para nombres nuevos como `parse-contract`.
2. "ningún componente que salga de él tiene más de dos interfaces": no aclara si `kimun.X.interface.<sub>` cuenta como interfaz distinta. Obligaría a elegir un criterio de conteo para verificar el Done When.
3. "se mueve la función que lo causa al brick dueño del tema y se anota": no define cómo identificar al dueño ni dónde ni en qué formato anotar. Obligaría a inventar ambos.
4. "docs vigentes": no define qué se considera vigente. Obligaría a decidir qué documentos se actualizan.
5. "Los tests se mueven con su código": no dice qué hacer con un test que cubre funciones de destinos distintos.
6. "Rama refactor/partir-models sobre main": no indica si la rama ya existe ni qué hacer si existe.
7. "scripts/test_jvm.sh", "bb test": no fija criterio de aceptación ni línea base previa. Obligaría a inventar un umbral.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** namespaces de `components/models` y sus tests; configuración de poly (workspace y projects); búsqueda de referencias a cada namespace movido en código, scripts, projects y docs.
- **Cambios previstos:** crear los componentes destino (template, selector, extractor, renderer, typed-document, document-model, triple-class, parse-contract); mover cada namespace con su test; reescribir `ns` y `require`; ajustar projects; eliminar `components/models` cuando quede vacío.
- **Dependencias:** el orden de movimientos sigue los `require`. Si poly detecta un ciclo, se mueve la función causante y se anota.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`; comprobar que `components/models` no existe y contar interfaces por componente.

## FUTURO

- Un humano decide los criterios de las ambigüedades 1 a 4 y 7 (conteo, anotación de ciclos, docs vigentes, umbral de tests).
- Un humano decide cómo tratar la rama existente (ambigüedad 6) y el destino de los tests mixtos (ambigüedad 5).
- Un ejecutor posterior aplica los cambios y corre las validaciones una vez resueltas las ambigüedades.
