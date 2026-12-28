**REFORMULACION**
- **Propósito:** dar a kimun un comando de solo lectura que, para una fuente (archivo o archivo y parte), liste qué hechos perderían respaldo si la fuente dejara de decirlos y cuáles seguirían sostenidos y por qué otro respaldo. Incluye mejoras de salida en texto (declare about, publications show/diff, languages), backing de proposiciones que ya no se dicen, export RDF a archivo y una convención de líneas explícita.
- **Resultado:** sobre el ejemplo armado con `armar.sh`, el comando responde la pregunta 11 (SAML en QA seguiría sostenido por config/qa.yaml si el README callara) sin escribir en el proyecto. Cada punto tiene test y salida antes/después, o una nota de que no se reprodujo.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** `--format json` y `edn` solo se amplían, no cambian. Fuera de alcance: qué hechos ve una regla de contexto, probar afirmaciones, validar en publicaciones pasadas, atributos de sentido o verdad.

**AMBIGUEDADES**
1. «Una forma y un comando de solo lectura»: no se nombran ni la forma ni el comando. Habría que inventar nombre, flags y formato de salida.
2. «las líneas se cuentan igual en todas las respuestas o cada una dice cómo cuenta»: no se elige convención. Habría que decidir cuál de «dos convenciones de líneas» es la canónica.
3. «languages no recorta su explicación ni cita rutas o nodos que un usuario no puede consultar»: no se define qué es consultable. Habría que inventar el criterio.
4. «muestra en qué parte y líneas se apoyaba»: «parte» y el formato de esa salida no están definidos.
5. «ids abreviados»: no hay longitud de abreviatura.
6. «la línea «not yet» correspondiente»: no se indica cuál línea ni su texto.
7. «el export RDF se puede dejar en un archivo con un comando»: no se dice el nombre del comando ni del flag.
8. «Reproducir cada punto»: los puntos concretos están en `runs/agente-nuevo/2026-12-28-cuarta-corrida.md`, que no está en el input. Solo hay un resumen.
9. «sin tocar el proyecto»: no queda claro si significa no escribir en el repo o no modificar el ejemplo.
10. «decisión de JP, D9»: D9 no está definido en el input.

**DRY-RUN** (hipotético, nada ejecutado)
- **Lecturas:** `runs/agente-nuevo/` (cuarta corrida y anteriores), `docs/v2/tests/agente-nuevo/preguntas.md` (pregunta 11), código de support/backing, certainty, publications y language-battery, `docs/v2/06-superficies-y-cli.md`, y la referencia `desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`.
- **Cambios previstos:** tests primero; contrafactual que quita los respaldos de la fuente dada y recalcula certainty en memoria; salidas en texto de declare about y publications show/diff; languages sin recorte; backing de proposiciones que ya no se dicen; export RDF a archivo; `:declared-at` en publications; línea «not yet» y portada de la ayuda; ejemplo en help_test; actualización de doc 06.
- **Dependencias:** `docs/v2/tests/agente-nuevo/armar.sh` para el ejemplo; entorno JVM.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados en Validation; `bb lint`; salidas antes/después del ejemplo en el informe.

**FUTURO**
- JP decide nombre y forma del comando y la convención de líneas.
- JP decide el alcance de D9 y el criterio de «consultable».
- Un nodo ejecutor implementa, reproduce los puntos y redacta el informe antes/después.
- JP confirma qué significa «sin tocar el proyecto».
