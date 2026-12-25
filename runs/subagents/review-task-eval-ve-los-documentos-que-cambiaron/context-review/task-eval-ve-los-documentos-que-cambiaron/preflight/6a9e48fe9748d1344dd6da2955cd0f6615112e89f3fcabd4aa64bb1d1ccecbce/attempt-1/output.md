## REFORMULACION

- **Propósito:** Corregir que `eval` responda con contenido viejo tras editar un documento leído por un reading, cuando la sesión se abrió desde la base y no recupera los lectores declarados ni vigila los archivos que ellos leen.
- **Resultado:** Las respuestas reflejan siempre el estado actual de los archivos, con independencia de cómo se abrió la sesión. Cambios en `project-session` y `workspace`, sus tests y un test del servicio que reproduzca el fallo. Además, revisar otros usos del alcance y de los lectores.
- **Repo:** No está explícito. El cwd es `kimun`, pero el input dice "comprobado commit por commit sobre deskops" (ver AMBIGUEDADES 1).
- **Límites:** No cambiar cómo se guarda la base. El rendimiento no debe empeorar.

## AMBIGUEDADES

1. "Entró con eeeef042 (comprobado commit por commit sobre deskops)": no queda claro si el repo objetivo es `kimun` o `deskops`, ni si el commit es el origen a corregir. Obligaría a inventar el repo y la rama base.
2. "más un test por el servicio": no indica ruta, harness ni nivel del test. Obligaría a inventar la forma de arrancar el servicio en el test.
3. "Que un alcance desconocido signifique vigilar todo, nunca nada": no define qué constituye un alcance desconocido. Obligaría a inventar la condición de detección.
4. "Que las tres formas de abrir desde la base": las tres formas no están enumeradas. Obligaría a adivinarlas.
5. "Revisar los otros usos del alcance y de los lectores con la misma pregunta": no hay lista de usos ni criterio de "la misma pregunta". Obligaría a decidir el perímetro de la revisión.
6. "no tardan más que antes" / "no empeorarlo": no hay línea base ni método de medición. Obligaría a inventar un umbral.
7. "eval, sparql, graph y /db/query": la lista de superficies verificables en Done When no se contrasta con Scope. No se sabe si las cuatro son obligatorias.

## DRY-RUN

- **Lecturas previstas:** `project-session`, `workspace`, sus tests actuales, `docs/v2/06-superficies-y-cli.md` (referencia) y los puntos de uso del alcance y de los lectores.
- **Cambios previstos:** (a) test que falle hoy: proyecto con reading, abrir, cerrar, reabrir desde base, editar documento, consultar; (b) que las tres aperturas registren los lectores conocidos; (c) que alcance desconocido active vigilancia total; (d) ajustar los demás usos según la revisión.
- **Dependencias:** watcher de archivos y declaraciones de lectores del reading.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, y comprobación manual de crear, editar y borrar en eval, sparql, graph y `/db/query`, con base, con `--memory` y mezclando ambas, sin reinicio.

## FUTURO

- Decidir repo y commit de referencia (ambigüedad 1).
- Definir la forma del test de servicio y las tres aperturas (2 y 4).
- Acordar la definición de alcance desconocido y el perímetro de la revisión (3 y 5).
- Medir línea base de apertura y reapertura (6).
- Confirmar si las cuatro superficies de Done When son obligatorias (7).
