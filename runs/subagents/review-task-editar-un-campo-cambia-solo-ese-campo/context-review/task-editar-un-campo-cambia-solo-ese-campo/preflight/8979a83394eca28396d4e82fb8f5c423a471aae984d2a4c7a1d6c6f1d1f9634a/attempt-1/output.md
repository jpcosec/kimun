## REFORMULACION

- **Propósito:** evitar que editar un campo de un documento de deskops borre contenido ajeno al campo (bloque sldb, claves no declaradas, campos vacíos), y que la web entregue archivos prohibidos mediante enlaces simbólicos.
- **Resultado:** editar un campo deja el resto del documento byte a byte igual; escribir el mismo valor no escribe nada; una ubicación ambigua falla sin escribir; una lista vacía de bloques sobre un archivo con contenido se rechaza; la regla de rutas de lectura de http evalúa la ruta real.
- **Repo:** kimun. Alcance: `fields set`, ediciones de campos en web y SDK, `save-blocks!`, la regla de rutas de http, sus tests y `docs/v2/06-superficies-y-cli.md`.
- **Límites:** no incluye el render de documentos nuevos ni las declaraciones de deskops.

## AMBIGUEDADES

1. "Si el tramo no se puede ubicar sin ambigüedad, falla y no escribe": no se define el criterio de ambigüedad (¿clave repetida, comentario, orden, indentación?), y eso obligaría a inventar una regla de localización.
2. "fields set y las ediciones de campos de la web y del SDK": no se enumeran las funciones ni los puntos de entrada concretos, y eso obligaría a inventar la superficie afectada.
3. "la regla de rutas de lectura de http" / "mira la ruta real": no se describe la regla actual ni qué significa "ruta real" (¿resolución de symlinks, `realpath`, comparación con la raíz del proyecto?).
4. "todos los documentos con proyección de un clon de deskops corregido": no se dice qué documentos cuentan ni cómo se obtiene el clon, y eso obligaría a inventar el conjunto de verificación.
5. "Antes de escribir se comprueba que todo lo demás quedó igual": no se indica cómo se compara ni qué ocurre si falla, y eso obligaría a inventar el mecanismo.
6. `files: []` y `summary: ''`: no hay lista de archivos, así que el ejecutor tendría que decidir qué tocar.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** implementación de `fields set`, `save-blocks!`, la regla de rutas de http, `docs/v2/06`, y los tests existentes.
- **Cambios previstos:** (a) tests que fallen hoy con frontmatter con claves no declaradas, anidadas, vacías, con comentarios y orden propio; (b) reemplazo del solo tramo del campo editado; (c) no-op si el valor es igual; (d) rechazo sin escritura si el tramo es ambiguo; (e) verificación previa a escribir; (f) rechazo de lista vacía de bloques; (g) regla de ruta real; (h) actualización de docs.
- **Dependencias:** fixtures de documentos de deskops corregidos; los scripts de validación.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, más comparación byte a byte antes y después en los documentos con proyección, y prueba de que ningún enlace entrega rutas bajo `.git`.

## FUTURO

- Un humano debe decidir qué documentos de deskops entran en el conjunto de verificación y de dónde sale el clon corregido.
- Un humano debe confirmar si la corrección de las declaraciones de deskops queda fuera de alcance, como indica el Scope.
- Un nodo posterior debe completar `files`, `summary` y el estado tras el trabajo.
- Un humano debe decidir el destino del commit y de la evidencia de cierre (`tests`, `commit`).
