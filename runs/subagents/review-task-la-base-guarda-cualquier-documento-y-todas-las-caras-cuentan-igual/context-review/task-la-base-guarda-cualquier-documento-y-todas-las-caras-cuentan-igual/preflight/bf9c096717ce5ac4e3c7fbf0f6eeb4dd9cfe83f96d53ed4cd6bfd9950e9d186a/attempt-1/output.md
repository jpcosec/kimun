## REFORMULACION
- **Propósito:** que la base guarde cualquier documento legible y que todas las caras (eval, graph, sparql) cuenten igual.
- **Resultado:** valores que superan el límite del motor se guardan completos y se leen idénticos; la identidad de una proposición afirmada por dos vías queda como una sola con sus dos fuentes; apertura, memoria y tamaño se miden antes y después.
- **Repo:** kimun. Referencia: `docs/v2/06-superficies-y-cli.md`.
- **Límites:** no cambiar de motor; no buscar dentro de los textos largos; no tocar nada fuera de tests y docs/v2 salvo lo que exija el cambio de almacenamiento.

## AMBIGUEDADES
1. "Un valor que pasa el límite del motor se guarda completo **por otra vía**": no dice cuál. Obligaría a inventar el mecanismo (almacén externo, blob, otra tabla).
2. "la identidad de una proposición afirmada **por dos vías**": no define qué constituye identidad ni qué fuente prevalece. Obligaría a elegir el criterio de fusión.
3. "eval, graph y sparql dan la misma **cuenta**": no especifica qué se cuenta (proposiciones, relaciones, tripletas) ni con qué pregunta. Obligaría a fijar la métrica.
4. "**deskops con las declaraciones corregidas**": no dice qué corrección se aplica ni si se edita deskops o se reingiere. Obligaría a inventar el procedimiento.
5. "reabre **sin releer todo**" y "apertura, memoria y tamaño": no hay umbrales. Obligaría a inventar criterios de éxito.
6. "Dentro: ... docs/v2": solo se referencia `06-superficies-y-cli.md`, pero no se indica qué documento u apartado cambiar.
7. "Ningún documento **legible**": "legible" no está definido (codificación, tamaño, tipo de contenido).

## DRY-RUN
Ejecución hipotética, sin ejecutar nada:
- **Lecturas:** la tarea, `docs/v2/06-superficies-y-cli.md`, el código de almacenamiento de valores y de proposiciones, y los tests de JVM existentes.
- **Cambios previstos:** tests que fallen hoy por caso; una ruta alternativa para valores largos con lectura idéntica; una fusión de proposiciones duplicadas que conserve ambas fuentes; actualización de docs/v2; medición de apertura, memoria y tamaño antes y después.
- **Dependencias:** motor actual sin cambio; entorno bb y JVM.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, y la comparación de las tres caras sobre un proyecto con lector y proyección.

## FUTURO
- Un humano debe elegir la vía de almacenamiento para valores largos.
- Un humano debe fijar el criterio de identidad de proposiciones y la métrica de cuenta.
- Un humano debe decidir si las declaraciones de deskops se corrigen a mano o por reingesta.
- Otro nodo debe implementar los tests, el cambio de almacenamiento, la fusión y la medición.
