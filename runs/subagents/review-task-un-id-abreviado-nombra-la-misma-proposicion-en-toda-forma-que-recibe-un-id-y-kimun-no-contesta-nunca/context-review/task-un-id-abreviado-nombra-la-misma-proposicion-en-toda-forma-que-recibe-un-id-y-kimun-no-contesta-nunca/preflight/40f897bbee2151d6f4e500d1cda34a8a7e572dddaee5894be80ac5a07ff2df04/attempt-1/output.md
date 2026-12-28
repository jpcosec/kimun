## REFORMULACION

- **Propósito:** que el id abreviado de una proposición (el de 12 caracteres que muestran las respuestas en texto) se resuelva igual que el id completo en todas las formas y comandos que reciben un id de proposición.
- **Resultado esperado:** `(certainty "prop:b2db2b871cde")` responde lo mismo que con el id completo. Si hay coincidencias múltiples, responde `proposition/ambiguous` con candidatos. `:never-said` solo aparece cuando ninguna publicación ni la sesión tiene la proposición. El error de `assert-prop` con cadena indica qué se esperaba y cómo escribirlo. La respuesta de `check` para un contexto sin reglas propias no trae resultados ajenos, o indica de qué contexto son.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** dentro, la resolución de ids y los mensajes, con ayuda y tests. Fuera, qué hechos ve cada regla (decisión D9), el texto de eval/doctor y los atributos de sentido o verdad.

## AMBIGUEDADES

1. "acepta el id abreviado que kimun muestra (6 caracteres o más)" vs. "el id de 12 caracteres que las respuestas en texto muestran". No está claro si la forma abreviada es la de 12 caracteres o cualquier prefijo de 6 o más. Obligaría a inventar la longitud mínima y la forma canónica.
2. "si varios coinciden contesta proposition/ambiguous con los candidatos". No se define el formato de los candidatos ni cuántos se listan.
3. "ninguna publicación ni la sesión la tienen". No se define qué fuentes forman "publicación" ni cómo se busca en la sesión. Obligaría a inventar el alcance de la búsqueda.
4. "La respuesta de check … no trae resultados de reglas que no son de ese contexto, o dice de cuál contexto son". Son dos opciones y no se elige. Además, D9 mantiene el juicio con los hechos de todos los contextos. Obligaría a decidir si se filtra o se anota.
5. "El error de assert-prop con una cadena dice qué se esperaba y cómo escribirlo". No hay texto del mensaje ni formato. Obligaría a redactarlo.
6. "las demás formas del catálogo que reciben un id de proposición". El catálogo no se enumera. Obligaría a inventar el inventario de formas afectadas.
7. "lo que no se reproduzca se informa y no se toca" y "su salida antes y después en el informe". No se define el criterio de "no reproducido" ni dónde está el informe.

## DRY-RUN

Ejecutor futuro, hipotético, sin ejecutar nada:

- **Lecturas:** `runs/agente-nuevo/2026-12-28-quinta-corrida.md`, `docs/v2/06-superficies-y-cli.md`, el código de resolución de prefijos de `declare about --proposition`, y los componentes que atienden certainty, backing, backing-without, operational-value, declare about/without, assert-prop y check.
- **Reproducción:** ejecutar el ejemplo de `docs/v2/tests/agente-nuevo/armar.sh` y registrar las salidas de los tres puntos con id abreviado y con id completo.
- **Cambios previstos:** tests primero, que fallen con el comportamiento actual. Luego, una función única de resolución de prefijos reutilizada por todas las formas. Después, el mensaje de `assert-prop` y la respuesta de `check`. La lógica nueva va en el componente dueño, no en `command`.
- **Dependencias:** la corrida citada, el script de armado y el tope de tamaño del lint.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.support kimun.declaration-files kimun.graph kimun.shacl kimun.errors kimun.service` y `bb lint`. Registrar salidas antes y después.

## FUTURO

- Un humano debe confirmar D9 y la decisión de filtrar o anotar en `check`.
- Un humano debe fijar dónde se guarda el informe y qué cuenta como "no reproducido".
- Otro nodo puede enumerar el catálogo de formas que reciben id de proposición.
