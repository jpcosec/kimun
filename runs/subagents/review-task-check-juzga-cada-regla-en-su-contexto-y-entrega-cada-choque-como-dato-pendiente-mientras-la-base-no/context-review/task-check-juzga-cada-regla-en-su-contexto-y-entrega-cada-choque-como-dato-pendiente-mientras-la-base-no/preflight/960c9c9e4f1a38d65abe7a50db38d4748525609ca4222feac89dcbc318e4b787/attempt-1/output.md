## REFORMULACION

- **Propósito:** que `check NOMBRE --context C`, `check` sin nombre (parte «rules»), `validate-shapes` y `operational-value` juzguen cada regla solo con los hechos del contexto donde se dice, o de un contexto más general, que estén vigentes y compartan las propiedades escritas de la regla. Un choque que quede se entrega como dato pendiente, con código de salida 4 (conflict) y tipo de error propio.
- **Resultado:** en la publicación 3 del ejemplo `api-de-pagos --context qa` sale 0; en la publicación 2 sale 4 con el choque completo. Los casos 1a, 1b y 1g del prototipo pasan como tests del producto. Se informa qué hallazgos de reglas cambian en este repo.
- **Repo:** kimun.
- **Límites:** no leer `kimun/absolute` ni `kimun/outweighs`; no tratar estados «violación» ni «resuelto por»; no juzgar reglas que comparan contextos entre sí; no guardar el choque; no cambiar el esquema de la base ni añadir atributos de sentido o verdad.

## AMBIGUEDADES

1. «los dichos ahí o en un contexto más general según skos/broader entre nombres de contextos». No se indica la dirección de `broader` ni qué hacer con ciclos o con contextos sin padre declarado.
2. «si la regla dice de qué habla con dcterms/subject, no cuenta un hecho que dice hablar de otra cosa». No se define si «compartir» exige igualdad exacta de todas las propiedades escritas o basta con alguna.
3. «las reglas de def-type si no son proposiciones (decir en el informe cómo quedan)». No hay criterio para distinguir una proposición de una regla def-type.
4. «lo nuevo va en el componente dueño». No se nombra qué componente posee la tabla de errores ni la ayuda.
5. «qué se puede escribir para resolverlo, cada una con su comando». Con el estado fijo en pendiente, no se listan las salidas concretas ni sus comandos.
6. «Medir el costo sobre este repo y decirlo». No se fija la métrica (tiempo, memoria, número de hechos cargados).

## DRY-RUN

Simulación sin ejecutar nada.

- **Lecturas previstas:** diseño §0, §4.2 (pasos 1 a 4 y 7), §4.3 ejemplo 1, §5 y §6.2; `diseno-coherencia-por-contexto.md`; la sección de JP en el README del plan; `metodologia.clj` (casos 1a, 1b, 1g); el ejemplo `docs/v2/tests/agente-nuevo/proyecto` en sus tres publicaciones.
- **Cambios previstos:**
  - Filtrado de hechos por contexto, `broader`, vigencia y propiedades escritas en `components/shacl/src/kimun/shacl/core.cljc` y en `adapters/semantic/kimun_semantic/ops.py`.
  - Representación del choque como dato y código 4 con tipo de error propio.
  - Enrutado de `check`, `validate-shapes` y `operational-value` en `components/command`, con el riesgo de su tope de tamaño de lint.
  - Actualización de la ayuda y de `docs/v2/06-superficies-y-cli.md`.
  - Fixtures y tests primero.
- **Dependencias:** `kimun.proposition.properties`, `kimun.proposition.validity`, datos `skos:broader` entre contextos.
- **Validaciones futuras:**
  - `scripts/test_jvm.sh` con los namespaces listados en Validation.
  - `bb lint`.
  - Publicación 2: `check api-de-pagos --context qa` sale con 4 y muestra los dos hechos, sus fuentes y en qué difieren.
  - Publicación 3: mismo comando sale con 0.
  - Casos 1a, 1b y 1g verdes.
  - Una corrida del motor por contexto con métrica de costo registrada.

## FUTURO

- Decidir el diseño de la resolución de choques (corte 5), que este encargo deja fuera.
- Decidir si el criterio de «proposición» para def-type lo fija la base o el producto.
- Decidir qué componente es el dueño de errores y ayuda, y cómo tratar el tope de tamaño de `command`.
