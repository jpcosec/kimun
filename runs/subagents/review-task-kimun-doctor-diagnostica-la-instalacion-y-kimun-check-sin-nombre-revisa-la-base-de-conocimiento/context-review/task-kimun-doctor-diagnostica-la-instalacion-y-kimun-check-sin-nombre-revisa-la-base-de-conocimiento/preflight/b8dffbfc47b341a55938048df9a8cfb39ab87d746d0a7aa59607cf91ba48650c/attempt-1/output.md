## REFORMULACION

- **Propósito:** separar `kimun doctor` (diagnóstico de la instalación) de `kimun check` sin nombre (estructura, respaldo y reglas de la base de conocimiento), corrigiendo que doctor hoy mezcla ambas cosas.
- **Resultado:** doctor funciona en cualquier directorio y solo informa sobre la instalación. Check sin nombre agrupa las comprobaciones de base con los mismos hallazgos y códigos que hoy da doctor. Ningún hallazgo se pierde y `kimun check NAME` no cambia.
- **Repo:** kimun. Afecta a `components/doctor`, al comando check, a sus ayudas, a `docs/v2/06-superficies-y-cli.md`, a consumidores internos y a tests.
- **Límites:** no cambia qué juzga una regla ni con qué hechos, no toca choques pendientes ni atributos de sentido o verdad.

## AMBIGUEDADES

1. "de sus once comprobaciones, nueve son de la base y dos de la instalación". El input no enumera cuáles son. Para repartirlas habría que inventar la clasificación.
2. "y si está parado en un proyecto de kimun". No se define qué cuenta como proyecto de kimun.
3. "sus códigos de salida no usan el de una regla rota". No se dan los códigos nuevos de doctor ni el que corresponde a un componente faltante.
4. "versión, pod, Python y librerías del motor de reglas, base local (…), residente". "Residente" no está definido y no se indica qué se comprueba exactamente.
5. "lo dice y remite a kimun doctor". No se fija el texto ni el formato de ese aviso.
6. "moverlo a lo que corresponda" y "el lanzador de la prueba del agente nuevo si usa doctor". No se indica el destino de los llamadores ni cómo identificar el lanzador.
7. "lo nuevo va en el componente dueño". No se dice qué componente es dueño de check.
8. "dice que la instalación está completa". No se define el criterio de instalación completa.

## DRY-RUN

Lectura hipotética, sin ejecutar nada:

- Leer §6 de `diseno-contexto-como-propiedades.md`, su tabla y las medidas de `doctor-r3.txt`, y la sección de JP del README del plan.
- Escribir tests primero: directorio vacío (sin «ok» mudo), Python ausente como componente faltante, pod ausente informado, paridad de hallazgos de check con doctor sobre el ejemplo y sobre este repo.
- Cambios previstos: separar en `components/doctor` las comprobaciones de instalación; añadir el comando check con grupos estructura, respaldo y reglas; actualizar las tres ayudas y `06-superficies-y-cli.md`; buscar con grep los llamadores de doctor y reubicarlos.
- Dependencias: la clasificación de comprobaciones (ambigüedad 1) y el componente dueño (ambigüedad 7).
- Validaciones futuras: `scripts/test_jvm.sh` con los namespaces listados y `bb lint`.

## FUTURO

- Un ejecutor o humano decide los códigos de salida nuevos y el texto del aviso de remisión.
- Un humano decide el destino de los llamadores de doctor y el componente dueño de check.
- Un ejecutor produce la implementación test-first y el diff de la ayuda y de la documentación.
