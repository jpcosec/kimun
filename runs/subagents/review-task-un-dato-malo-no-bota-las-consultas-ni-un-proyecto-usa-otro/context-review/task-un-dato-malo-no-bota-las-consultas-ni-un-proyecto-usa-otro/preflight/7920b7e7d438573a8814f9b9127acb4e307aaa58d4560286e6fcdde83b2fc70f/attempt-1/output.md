## REFORMULACION

- **Propósito:** que un documento malo no tumbe las consultas ni el comando que lo arregla, y que ningún proyecto use declaraciones de otro repositorio.
- **Resultado:** los documentos que no se pueden leer o convertir van a reading-errors con archivo, campo y causa, y sus proposiciones quedan fuera. Las consultas responden y avisan. La búsqueda de la raíz se detiene en el repositorio git actual y una sola función la calcula. `fields set` puede corregir notas con valores inválidos.
- **Repo:** kimun (directorio de trabajo; la tarea no lo nombra).
- **Límites:** dentro, lectura de documentos y proyecciones, búsqueda de la raíz, sus tests y docs/v2/06. Fuera, errores en los archivos de declaraciones (siguen deteniendo) y el modo `--tolerant`.

## AMBIGUEDADES

1. "Los cuatro casos de la prueba responden bien": la tarea no enumera los cuatro casos. Solo menciona un documento sin permiso de lectura, una nota con valor inválido, un frontmatter roto y "un proyecto sin carpeta kimun/". Obliga a inventar cuál es el cuarto y cuál es la respuesta esperada en cada uno.
2. "Lo que no se puede leer o convertir va a reading-errors con archivo, campo y causa": no define el formato ni la ubicación de reading-errors, ni si un frontmatter roto cuenta como "no convertir".
3. "Las consultas responden y avisan que hubo documentos con problemas": no define el canal del aviso (stderr, código de salida, campo en la respuesta).
4. "fields set puede arreglar una nota con un valor inválido": `fields set` no aparece en Dentro. No se sabe si requiere cambios o solo verificación.
5. "un proyecto sin carpeta kimun/": no dice qué hacen `add` y las consultas cuando no hay raíz válida (error, creación o no-op).
6. "Una sola función calcula la raíz": sin nombre, ubicación ni firma.
7. "sus tests y docs/v2/06": no indica si docs/v2/06 se edita o solo se consulta.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** docs/v2/06-superficies-y-cli.md, el código de lectura de documentos y proyecciones, el código de búsqueda de raíz, los tests existentes y el comando `fields set`.
- **Cambios previstos:** un test que falle hoy por cada caso; captura de errores de lectura o conversión por documento hacia reading-errors, excluyendo sus proposiciones; consultas que avisan; búsqueda de raíz detenida en el límite git; una única función de raíz.
- **Dependencias:** el formato de reading-errors (ambigüedad 2), el comportamiento de `fields set` (4) y el caso sin raíz (5).
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, y comprobar que ningún comando lee ni escribe en un `kimun/` fuera del repositorio.

## FUTURO

- Un humano debe fijar cuáles son los cuatro casos antes de cerrar la tarea.
- Un humano debe decidir si docs/v2/06 se reescribe o solo se revisa.
- El ejecutor produce los tests, el commit (evidencia de cierre) y los resultados de validación.
