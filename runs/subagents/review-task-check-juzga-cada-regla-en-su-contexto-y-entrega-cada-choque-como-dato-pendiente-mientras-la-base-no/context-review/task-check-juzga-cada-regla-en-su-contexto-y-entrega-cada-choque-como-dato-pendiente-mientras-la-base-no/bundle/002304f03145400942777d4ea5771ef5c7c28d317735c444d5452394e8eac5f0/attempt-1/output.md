## REFORMULACION

- **Propósito:** que kimun juzgue cada regla solo con los hechos del contexto donde se dice, sus contextos más generales (skos/broader), los vigentes y los que comparten las propiedades escritas de la regla. Un choque que quede se entrega como dato pendiente.
- **Resultado:** `check` (con y sin nombre), `validate-shapes` y `operational-value` devuelven el choque con contexto, término, regla, hechos (id, propiedades, fuente, quién, publicación), diferencias y salidas con su comando. El estado es siempre pendiente y el código de salida es 4 (conflict), con tipo de error propio. Se actualizan la ayuda y `docs/v2/06-superficies-y-cli.md`. Los casos 1a, 1b y 1g del prototipo pasan a ser tests del producto.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no leer `kimun/absolute` ni `kimun/outweighs`; no tratar los estados «violación» ni «resuelto por»; no juzgar reglas que comparan dos contextos; no guardar el choque; no cambiar el esquema de la base; no añadir atributos de sentido o verdad.

## AMBIGUEDADES

1. «la base que no se puede leer» (código 3) y «mientras la base no declare cómo se resuelve»: no se define qué es «la base» ni qué separa «no se puede leer» de «no declara». Habría que inventar ese criterio.
2. «tipo de error propio» y «la tabla de errores»: no se da el nombre del tipo ni se indica dónde está la tabla.
3. «lo nuevo va en el componente dueño»: no se nombra qué componente es dueño de la lógica de contexto ni del choque.
4. «Medir el costo sobre este repo y decirlo»: no hay formato ni umbral; no se sabe si basta reportar o si hay un límite.
5. «decir en el informe cómo quedan» (reglas def-type) y «el informe» en *Done When*: no se indica dónde va el informe ni cómo se decide que una regla «no es proposición».
6. «docs/v2/tests/agente-nuevo/proyecto en sus tres publicaciones» y «la pregunta 13 de docs/v2/tests/agente-nuevo/preguntas.md»: ni el contenido de las publicaciones ni la pregunta están en el input.
7. «JP (2026-12-29, …)»: la cita es posterior a la fecha del TaskDoc (`at: 2026-12-28`) y a la fecha de hoy.

## DRY-RUN

Hipotéticamente, un ejecutor futuro haría esto sin ejecutar nada ahora:

- **Lecturas:** diseño §0, §4.2 (pasos 1–4 y 7), §4.3 ej. 1, §5, §6.2; diseño de coherencia; README de JP; `metodologia.clj`; `components/shacl/src/kimun/shacl/core.cljc`; `adapters/semantic/kimun_semantic/ops.py`; `docs/v2/06`.
- **Cambios previstos:** primero escribir los tests (1a, 1b, 1g y el caso punta a punta de las tres publicaciones). Luego filtrar hechos por contexto (skos/broader), vigencia (`kimun.proposition.validity`) y propiedades compartidas (`kimun.proposition.properties`). Construir el choque como dato, añadir el código 4 y su tipo de error, ajustar `check`, `validate-shapes`, `operational-value` y la ayuda, y crear fixtures.
- **Dependencias:** `kimun.shacl`, `kimun.proposition`, `kimun.errors`, `kimun.surface`, `kimun.command` (cerca del tope de lint).
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados, `bb lint`, y la medición de costo de una corrida por contexto.

## FUTURO

- Decidir qué es «la base» y cómo se declara la resolución (corte 5, fuera de este encargo).
- Decidir el criterio de código 3 frente a código 4.
- Proveer el contenido de las tres publicaciones y de la pregunta 13.
- Fijar el formato y el umbral del costo medido y el lugar del informe.
- Confirmar el componente dueño de cada pieza.
