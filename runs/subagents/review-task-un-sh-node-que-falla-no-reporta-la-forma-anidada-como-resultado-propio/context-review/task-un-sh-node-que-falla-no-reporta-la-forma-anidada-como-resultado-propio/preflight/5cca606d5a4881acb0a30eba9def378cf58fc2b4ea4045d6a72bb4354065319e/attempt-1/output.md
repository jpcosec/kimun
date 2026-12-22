## REFORMULACION

- **Propósito:** que el reporte de validación de kimun no trate los hallazgos de una forma anidada por `sh:node` (y por `sh:or`, `sh:not`, `sh:and`) como resultados propios.
- **Resultado:** un único resultado por violación, con foco y valor correctos y `sourceShape` igual a la propiedad de la forma externa. Caso de referencia: `piece-backend` depende de `piece-legacy` con `(owl/deprecated piece-legacy true)`.
- **Repo:** kimun (inferido de las rutas; el input no lo nombra).
- **Límites:** no exponer `sh:detail` en el reporte. Tocar `adapters/semantic/kimun_semantic/ops.py`, `adapters/semantic/tests/test_reason_validate.py` y `components/rdf/test/kimun/rdf/shapes_test.cljc`.

## AMBIGUEDADES

1. **Capa afectada.** El input cita `components/rdf/test/kimun/rdf/shapes_test.cljc` ("bb test kimun.rdf.shapes-test"), pero solo describe el cambio en `validate_op` de Python. Si el duplicado también se genera en Clojure, habría que inventar el cambio allí. Falta saber si ese archivo solo se usa para validar o también cambia.
2. **Forma del caso incompleta.** El input dice "(sh/node PieceNotDeprecated) dentro de la forma NoDependencyOnADeprecatedPiece", pero no define ninguna de las dos formas. Eso obliga a inventar las shapes de prueba.
3. **sourceShape.** El input dice "como sourceShape la propiedad de la forma externa", sin indicar cuál es esa propiedad (`sh:path`) en `NoDependencyOnADeprecatedPiece`. Habría que elegirla.
4. **Tratamiento de sh:detail.** El input dice "Fuera de alcance: exponer sh:detail en el reporte", pero no aclara si debe descartarse o conservarse internamente, ni qué hacer con los `sh:detail` que ya existan.
5. **Casos de sh/or, sh/not y sh/and.** El input dice que se "fijan con test para que no cambien", sin dar las formas concretas de esos tres tests. Habría que inventarlas.

## DRY-RUN

- **Lecturas:** `validate_op` en `ops.py`; `test_reason_validate.py`; `shapes_test.cljc`; el reporte SHACL producido por pySHACL para el caso de referencia.
- **Cambios previstos:** que `validate_op` recorra solo los objetos de `sh:result` del `sh:ValidationReport`, en vez de todo sujeto de tipo `sh:ValidationResult`. Añadir tests de regresión para `sh/node`, `sh/or`, `sh/not` y `sh/and`, cada uno esperando exactamente un resultado (foco `piece-backend`, valor `piece-legacy`).
- **Dependencias:** pySHACL en `adapters/semantic/.venv`; herramienta `bb`.
- **Validaciones futuras:** `bb lint`; `adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests/test_reason_validate.py`; `bb test kimun.rdf.shapes-test`. Todas deben quedar en verde con un resultado por caso.

## FUTURO

- Decidir si `sh:detail` se descarta o se conserva internamente (decisión humana).
- Producir las shapes concretas de los tests y la evidencia de cierre (`tests`, `commit`) en la fase de ejecución.
