**REFORMULACION**
- **Propósito:** que kimun no reporte como violaciones propias los hallazgos de una forma usada dentro de `sh:node`, `sh:or`, `sh:not` o `sh:and`.
- **Resultado:** un único resultado por caso, con foco y valor correctos y `source_shape` de la forma externa. El caso de referencia es `piece-backend` depende de `piece-legacy`, deprecada.
- **Repo:** `kimun`. Cambio de código solo en `validate_op` (`adapters/semantic/kimun_semantic/ops.py`), con tests en `adapters/semantic/tests/test_reason_validate.py` y `components/rdf/test/kimun/rdf/shapes_test.cljc`.
- **Límites:** no exponer `sh:detail`. Sin cambios en Clojure fuera de un test.
- **Input incompleto:** el encargo pide rituales, pills, átomos y archivos, pero el input solo trae `pills: []`, `atoms: []`, `files: []` y el TaskDoc. El contenido de los archivos no se entregó.

**AMBIGUEDADES**
1. "hoy recorre todo sujeto de tipo sh:ValidationResult": no se muestra el código actual de `validate_op`. Habría que inventar cómo se selecciona hoy el conjunto de resultados.
2. "source_shape no cambia de criterio": no se indica cómo se resuelve hoy para nodos blancos. Habría que inventar la lógica.
3. Goal: "como sourceShape la propiedad de la forma externa" frente a Test: "source_shape NoDependencyOnADeprecatedPiece". Una dice propiedad y la otra forma. Habría que elegir una.
4. Done When: "idem con sh/or, sh/not y sh/and" no dice en qué suite. Implementation Path lo ubica en Python, pero no aparece en Validation.
5. Scope incluye `shapes_test.cljc` y Implementation dice "solo gana un test", pero no dice cuál. Habría que inventar el caso Clojure.
6. "closeout_evidence: tests, commit": no se indica formato ni mensaje de commit.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** `validate_op` en `ops.py`, `test_reason_validate.py`, `shapes_test.cljc`, la especificación SHACL Core §4.7.1 y los resultados de pySHACL citados.
- **Cambios previstos:** en `validate_op`, recorrer solo los objetos `sh:result` del `sh:ValidationReport` y descartar `sh:detail`. Añadir un test por forma (`sh:node`, `sh:or`, `sh:and`, `sh:not`) que espere un resultado. Añadir un test en `shapes_test.cljc`.
- **Dependencias:** pySHACL, venv `adapters/semantic/.venv`, `bb`.
- **Validaciones futuras:** `bb lint`; `pytest test_reason_validate.py`; `bb test kimun.rdf.shapes-test`.

**FUTURO** (no es ambigüedad)
- Un ejecutor debe resolver las ambigüedades 1 a 6 antes de cambiar código, o un humano debe fijarlas.
- Un nodo posterior o un humano decide si `sh:detail` se expone en otra tarea.
- Un humano decide cuándo se cierra la tarea en el ritual `ritual-execution`.
