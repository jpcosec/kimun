## REFORMULACION

- **Propósito:** que kimun responda, en solo lectura, qué hechos de una fuente dejarían de tener respaldo si la fuente dejara de decirlos, cuáles seguirían sostenidos y por qué otro respaldo. Además, que las salidas en texto se lean.
- **Resultado:** una forma y un comando nuevos (contrafactual, reusa backing y recalcula certainty en memoria); texto legible en `declare about`, `publications show` y `publications diff`; `languages` sin recortes; backing de proposiciones que ya no se dicen; export RDF a archivo; convención de líneas; `:declared-at` en publications; ayuda y `docs/v2/06-superficies-y-cli.md`. Tests primero.
- **Repo:** kimun.
- **Límites:** fuera de alcance las reglas de contexto (D9), probar afirmaciones sin escribirlas, validar en publicaciones pasadas, atributos de sentido o verdad, y cambiar la forma de `--format json` o `edn` (solo se agrega).

## AMBIGUEDADES

1. «Una forma y un comando de solo lectura»: no dice nombre ni sintaxis de la forma ni del comando. Habría que inventarlos.
2. «las líneas se cuentan igual en todas las respuestas o cada una dice cómo cuenta»: deja abierta la convención de líneas.
3. «muestra en qué parte y líneas se apoyaba»: «parte» no se define (¿sección, nodo, fragmento?). Habría que inventar la granularidad.
4. «el export RDF se puede dejar en un archivo con un comando»: no dice qué comando ni qué opción.
5. «ids abreviados»: no dice cuántos caracteres ni con qué regla.
6. «la línea «not yet» correspondiente»: no identifica cuál es en la ayuda.
7. «no recorta su explicación ni cita rutas o nodos que un usuario no puede consultar»: no dice con qué se reemplazan las rutas o nodos.
8. «que no liste un lector cuya fuente se perdió»: no define «lector» ni qué mostrar en su lugar.
9. «su salida antes y después en el informe»: no dice dónde está ni cómo es el informe.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** `runs/agente-nuevo/` (cuarta corrida y anteriores), `docs/v2/tests/agente-nuevo/preguntas.md` (pregunta 11), código de support/backing, certainty, publications y language-battery, `docs/v2/06-superficies-y-cli.md`, y el ejemplo de `armar.sh`.
- **Cambios previstos:** escribir tests primero (help_test y salidas de las vistas de texto). Luego implementar el comando contrafactual: quitar los respaldos que vienen de la fuente, recalcular certainty en memoria y responder «seguiría sostenido por X» o «quedaría sin respaldo». Después ajustar las salidas en texto, el backing de lo que ya no se dice, el export, la convención de líneas, `:declared-at`, la ayuda y la documentación.
- **Reproducción previa:** reproducir cada punto con `armar.sh`. Lo que no se reproduzca se informa y no se toca.
- **Dependencias:** el ejemplo de SAML en `config/qa.yaml`.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados, `bb lint`, comparación de salidas antes y después, y verificación de que json y edn solo ganan campos.

## FUTURO

- Decisión de JP sobre D9 (qué hechos ve una regla de contexto). Queda fuera de esta tarea.
- Redacción del informe antes/después y su cierre: lo produce otro nodo o el ejecutor, según se decida.
- Cualquier ampliación hacia atributos de sentido o verdad requiere decisión humana.
