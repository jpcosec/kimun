**REFORMULACION**
- **Propósito:** que una forma usada por sh/node, sh/or, sh/not o sh/and no produzca resultados propios en el reporte de validación.
- **Resultado:** un único resultado con foco y valor correctos, cuyo sourceShape sea la propiedad de la forma externa.
- **Repo:** kimun (adaptador Python semantic y componente Clojure RDF).
- **Límites:** cambio de código solo en `validate_op`; sin exponer `sh:detail`; sin cambios de implementación en Clojure.

**AMBIGUEDADES**
1. "shapes_test.cljc solo gana un test; no hay cambio en Clojure" y "en Clojure las listas RDF son de otra tarea": no dice qué debe afirmar ese test ni qué caso le corresponde. Habría que inventarlo.
2. "Done When: ... idem con sh/or, sh/not y sh/and": no indica en qué archivo van esos casos. Implementation Path dice que en Python, pero Scope también incluye shapes_test.cljc. Habría que elegir.
3. "source_shape no cambia de criterio: si la propiedad es un nodo blanco, validate_op ya la nombra por la forma externa": afirma un comportamiento actual sin mostrarlo. Verificarlo obligaría a suponer el código vigente.
4. Goal exige el sourceShape correcto, pero Done When solo menciona foco y valor. No queda claro si el test debe verificar también sourceShape.

**DRY-RUN** (hipotético, nada ejecutado)
- **Lecturas:** `validate_op` en `ops.py`, `test_reason_validate.py`, `shapes_test.cljc`.
- **Cambios previstos:** en `validate_op`, iterar solo los objetos de `sh:result` del `sh:ValidationReport` y descartar los `sh:ValidationResult` anidados en `sh:detail`. En `test_reason_validate.py`, añadir los casos sh:node, sh:or, sh:not y sh:and con piece-backend/piece-legacy. En `shapes_test.cljc`, añadir un test de contenido por definir.
- **Dependencias:** pySHACL y el venv `adapters/semantic/.venv`. Las cifras (2 resultados con sh:node, 1 con los demás) se midieron el 2026-12-22.
- **Validaciones futuras:** `bb lint`; pytest sobre `test_reason_validate.py`; `bb test kimun.rdf.shapes-test`. Cada caso debe dar un resultado con foco piece-backend y valor piece-legacy.

**FUTURO**
- Un ejecutor produce el parche de `validate_op` y los tests de Python.
- Un humano decide si el test de `shapes_test.cljc` entra en esta tarea o en la de listas RDF.
- La tarea de listas RDF de Clojure cubre sh:or y sh:and con listas.
