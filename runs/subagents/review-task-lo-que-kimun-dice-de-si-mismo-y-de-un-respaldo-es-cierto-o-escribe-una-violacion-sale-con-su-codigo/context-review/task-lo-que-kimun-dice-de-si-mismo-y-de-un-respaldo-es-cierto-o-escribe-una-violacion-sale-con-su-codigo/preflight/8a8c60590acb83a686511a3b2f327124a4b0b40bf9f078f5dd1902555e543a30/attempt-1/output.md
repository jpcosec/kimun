## REFORMULACION

- **Propósito:** que kimun diga verdad sobre siete puntos (`eval -o FILE`, `check`/`validate-shapes`/`operational-value`, `certainty`, `declare about --path`, `sparql`, `propagation-plan`) y que un respaldo muestre archivo, parte, líneas, texto citado y publicación desde la que vale.
- **Resultado:** cada punto corregido o descrito con verdad en la ayuda, con test y salida antes/después en el informe. Sobre el ejemplo de la pregunta 10, una sola respuesta de kimun contesta entera.
- **Repo:** kimun (`/home/jp/proyectos/kimun`). Ejemplo en `docs/v2/tests/agente-nuevo/armar.sh`.
- **Límites:** dentro, los comandos nombrados, `docs/v2/06-superficies-y-cli.md` y los tests. Fuera, qué hechos ve una regla (decisión de JP, D9), validar en publicaciones pasadas y cualquier atributo de sentido o verdad. No se cambia el código de salida si rompe consumidores.

## AMBIGUEDADES

1. Cita: «sale con el mismo código que doctor (3) o la ayuda dice por qué no» frente a «Si cambiar el código de salida … rompe consumidores …, no se cambia». Obliga a inventar cómo comprobar consumidores (hooks, guardas, MCP, HTTP) y qué rama aplicar.
2. Cita: «una sola respuesta de kimun contesta la pregunta 10 entera». No dice qué comando o forma devuelve el respaldo completo (`about --proposition`, `declare about`, `certainty`). Obliga a inventar la interfaz.
3. Cita: «la primera publicación en que la proposición tiene esa fuente». No define si «desde qué publicación vale» es la primera aparición o la vigente si la fuente se retira después. Obliga a elegir la semántica.
4. Cita: «certainty distingue «nunca existió» de «dejó de sostenerse»». No fija el formato de salida ni el mensaje exacto para cada caso. Obliga a inventar el contrato.
5. Cita: «sparql dice qué perdió o cómo verlo». No dice si basta con la ayuda o si debe listar lo perdido. Obliga a elegir el alcance.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** la tercera corrida, las otras dos de `runs/agente-nuevo/`, `preguntas.md` (10–12), el código de cada comando, su ayuda y `docs/v2/06`.
- **Reproducción:** armar el ejemplo con `armar.sh` y anotar comando y salida de cada punto. Lo no reproducido se anota y no se toca.
- **Cambios previstos:** tests primero. Luego, `eval -o` escribe o falla con mensaje; ajustar código de salida o ayuda de `check`/`validate-shapes`/`operational-value`; diferenciar casos en `certainty` con publicación usando `publications`, `publication-diff` y `database/touched`; unir archivo, parte, líneas y texto en `about`/`declare about` reusando `declare anchors` y `oa:exact`; mensaje de `sparql`; texto de `propagation-plan`; actualizar `help_test` si cambia un ejemplo.
- **Dependencias:** `graph-store`, anclaje y exportación RDF.
- **Validaciones futuras:** `scripts/test_jvm.sh` sobre los namespaces listados y `bb lint`.

## FUTURO

- Decide JP si el código de salida cambia cuando no hay riesgo para consumidores o si se queda en la ayuda.
- Decide JP qué forma de respuesta es la canónica para la pregunta 10.
- Decide JP la semántica de «vale desde» cuando la fuente se retira.
- Lo producen los ejecutores: tests, cambios y el informe antes/después.
