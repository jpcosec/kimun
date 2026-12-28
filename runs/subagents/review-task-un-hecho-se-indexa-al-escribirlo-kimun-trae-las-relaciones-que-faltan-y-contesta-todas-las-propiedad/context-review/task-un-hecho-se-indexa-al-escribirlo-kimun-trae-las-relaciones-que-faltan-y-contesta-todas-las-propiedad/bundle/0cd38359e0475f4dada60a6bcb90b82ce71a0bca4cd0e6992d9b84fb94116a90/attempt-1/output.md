## REFORMULACION
- **Propósito:** que un hecho quede indexado al escribirse en kimun, y que kimun conteste sus propiedades, las de un contexto y qué hechos comparten un conjunto de propiedades. Es el corte 2 de `docs/v2/drafts/diseno-contexto-como-propiedades.md`.
- **Resultado:** cuatro relaciones nuevas declaradas con etiqueta y comentario (canal, vale mientras, pesa más que, es absoluta); una ayuda que dice con qué relación existente se escribe cada una de las demás; `kimun declare about --proposition ID`, `kimun declare about CONTEXTO` y una consulta por propiedades; ayuda de primera pantalla y `help declare`; `docs/v2/06-superficies-y-cli.md`; tests. Ningún identificador existente cambia.
- **Repo:** kimun.
- **Límites:** nada de esto juzga. Fuera: que la vigencia cambie `check`, `validate-shapes` u `operational-value`; choques como dato; cambiar identificadores o el esquema; atributos de sentido o verdad.

## AMBIGUEDADES
1. «en resources/kimun/vocab o donde vivan los vocabularios propios»: la ubicación no está fijada; habría que elegir el archivo destino.
2. «con cuál relación ya existente se escribe cada una de las otras (de qué habla, deprecado, vale hasta, sobreescrito por, parte de)»: el mapeo depende de §1–§2 del diseño, que no está en el input.
3. «lenguaje de la fuente deducido de su tipo de archivo»: no hay tabla de tipo de archivo a lenguaje.
4. «cuándo se dijo es siempre la publicación en que kimun lo vio»: no se dice cómo se obtiene esa publicación ni su fecha.
5. «Reusar backing y certainty para lo que el hecho ya trae»: no se indica qué dato de la base corresponde a cada propiedad.
6. «si hiciera falta subir la versión del esquema, parar e informar»: no hay criterio para saber si hace falta.
7. «lo nuevo va en el componente dueño»: el componente no se nombra, y el tope de tamaño del lint no tiene cifra.
8. «sobre el ejemplo… el hecho del README»: el README no está en el input, así que no se sabe qué hecho es.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc; `diseno-contexto-como-propiedades.md` §0–§3; `runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/` (sobre todo `escribir.sh` y su salida); el README del plan; `docs/v2/06-superficies-y-cli.md`; el código y vocabularios actuales de `declare`.
- **Cambios previstos:** primero los tests de `declare about` (proposición y contexto) y de la consulta; luego las relaciones nuevas en el vocabulario propio; el código en el componente dueño; la consulta; la ayuda de primera pantalla y de `help declare`; la documentación de `06`.
- **Dependencias:** el mapeo de §1–§2; el esquema sin cambios; el tope de tamaño del lint.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados y `bb lint`. El TaskDoc no incluye comprobación de identificadores existentes ni de la ayuda, aunque «Done When» las exige.

## FUTURO
- Un humano o un nodo de diseño fija la ubicación del vocabulario y el mapeo final de relaciones.
- Un humano decide si hace falta subir la versión del esquema; si hace falta, el ejecutor se detiene.
- Un nodo ejecutor escribe los tests y después el código.
- Un humano añade a «Validation» la comprobación de identificadores y de la ayuda.
- El bundle anuncia rituales, pills y átomos ligados, pero el input trae `pills: []` y `atoms: []` y ningún ritual del Board; falta completar el bundle.
