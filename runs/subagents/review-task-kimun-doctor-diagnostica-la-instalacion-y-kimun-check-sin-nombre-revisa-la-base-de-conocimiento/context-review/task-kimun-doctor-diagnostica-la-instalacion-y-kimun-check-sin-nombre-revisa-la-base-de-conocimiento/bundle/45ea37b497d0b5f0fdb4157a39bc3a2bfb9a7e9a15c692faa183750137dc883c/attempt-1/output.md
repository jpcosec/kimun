## REFORMULACION

- **Propósito:** separar `kimun doctor`, que diagnostica solo la instalación, de `kimun check` sin nombre, que revisa la base de conocimiento. El motivo es que doctor hoy mezcla ambas cosas y da «ok» con código 0 en un directorio vacío.
- **Resultado:** en un directorio vacío, doctor dice que la instalación está completa y que no hay proyecto. Check sin nombre da los hallazgos de base agrupados en estructura, respaldo y reglas, con los mismos códigos que hoy da doctor. Un componente ausente se informa en doctor y no como regla rota. `kimun check NAME` no cambia.
- **Repo:** `/home/jp/proyectos/kimun`, con foco en `components/doctor`, el comando check, la ayuda, `docs/v2/06-superficies-y-cli.md` y los consumidores internos.
- **Límites:** no cambia qué juzga una regla ni con qué hechos. No toca choques pendientes, choques como dato ni atributos de sentido o verdad.

## AMBIGUEDADES

1. «con los mismos códigos que hoy da doctor para ellos»: el TaskDoc no lista los códigos. Para cumplirlo habría que inventar la tabla, que solo aparece en el §6 del borrador, no incluido en el input.
2. «el lanzador de la prueba del agente nuevo si usa doctor»: el input no dice qué prueba ni qué lanzador es. Habría que adivinar el archivo afectado.
3. «la base vieja apartada» y «residente»: el input no define qué significa «apartada» ni qué comprueba la parte residente. Habría que inventar el criterio de cada comprobación.
4. «Validation» solo lista namespaces `kimun.doctor` y similares, sin `kimun.check`. El Done When exige el comportamiento de check, así que no está claro cómo se validaría.
5. «los rituales del Board, las pills ligadas, los átomos ligados»: el input trae `pills: []` y `atoms: []`, y no incluye rituales. No hay contexto adicional que cargar.

## DRY-RUN

Ejecutor hipotético, sin ejecutar nada:

- **Lecturas:** §6 del borrador y `doctor-r3.txt` (línea de base de hallazgos), la sección de JP en el README del plan, `components/doctor`, el componente command, la ayuda y `docs/v2/06`. Búsqueda de llamadores de `kimun doctor` en el repo.
- **Cambios previstos:** tests primero (directorio vacío, Python ausente, pod ausente, paridad de hallazgos en check). Después, separar las comprobaciones en dos mitades, añadir check sin nombre en su componente dueño, reubicar llamadores y actualizar la ayuda y la documentación.
- **Dependencias:** el §6 y `doctor-r3.txt`, que no están en el input.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados, y `bb lint`.

## FUTURO

- Un humano debe decidir los códigos de salida para componente faltante y para pod ausente.
- Otro nodo debe producir la tabla de reparto de las once comprobaciones entre instalación y base, a partir del §6.
- Un humano debe confirmar el nombre y ubicación de la prueba del agente nuevo, si existe.
