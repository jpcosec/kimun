## REFORMULACION
- **Propósito:** que `doctor` en deskops sea legible y accionable, separando lo mal formado de lo que solo falta declarar, y agrupando las causas repetidas.
- **Resultado:** (1) una clase usada en isa sin declarar genera un aviso por clase, con número de nodos y un ejemplo; (2) las violaciones de una misma forma y propiedad se agrupan con cantidad, ejemplos, forma, campo y valor esperado; (3) un comando muestra el detalle completo; (4) los links dentro de código no se tratan como links; (5) un `bind-type` a un tipo inexistente sigue siendo error. El resumen cabe en una pantalla y el código de salida distingue errores de avisos.
- **Repo:** kimun, con deskops como caso de verificación.
- **Límites:** dentro, `doctor`, typing, el parser de links, sus tests y docs/v2/06. Fuera, el motor SHACL, las declaraciones de deskops y `types check`, salvo que comparta la misma regla.

## AMBIGUEDADES
1. "Una clase usada en isa sin declararse deja de ser error": el input no define "isa" como palabra clave, relación o campo. Habría que inventar qué sintaxis detectar.
2. Goal dice "agrupa lo que tiene la misma causa", mientras que Implementación dice "violaciones de una misma forma y propiedad se juntan". Habría que elegir la clave de agrupación.
3. "Los links dentro de código no se leen como links": no dice cómo reconocer código (bloques cercados, código en línea o ambos).
4. "types check salvo que comparta la misma regla": no identifica la regla ni cómo comprobar que se comparte.
5. "Un comando para ver el detalle completo": sin nombre ni flags.
6. "el resumen de doctor cabe en una pantalla": sin medida (líneas o columnas).
7. Rationale: 820 + 3561 = 4381, pero el total declarado es 4382. Falta un error sin clasificar y habría que decidir a qué grupo pertenece.
8. Validation lista cuatro comandos, pero no define qué casos nuevos deben pasar para cada punto del Implementation Path.

## DRY-RUN
- **Lecturas previstas:** el módulo de `doctor`, typing, el parser de links, sus tests, docs/v2/06 y docs/v2/principios.md (referencia). Se tomaría como línea base el resumen actual de deskops (4382, 820, 3561).
- **Cambios previstos:** aviso agregado por clase no declarada; agrupación por forma y propiedad con cantidad y ejemplos; subcomando de detalle; el parser omite spans de código; el `bind-type` inexistente conserva el error; el código de salida no cambia en su distinción.
- **Dependencias:** resolver las ambigüedades 1, 2, 3 y 7 antes de escribir código.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`. Además, en deskops: que el resumen quepa en pantalla y que el total de hallazgos se conserve.

## FUTURO
- Decisiones humanas: nombre y forma del comando de detalle, medida de "pantalla", clasificación del error sobrante y si la agrupación sigue la causa o la forma más propiedad.
- Un nodo ejecutor implementa los cambios, escribe los tests y actualiza docs/v2/06.
