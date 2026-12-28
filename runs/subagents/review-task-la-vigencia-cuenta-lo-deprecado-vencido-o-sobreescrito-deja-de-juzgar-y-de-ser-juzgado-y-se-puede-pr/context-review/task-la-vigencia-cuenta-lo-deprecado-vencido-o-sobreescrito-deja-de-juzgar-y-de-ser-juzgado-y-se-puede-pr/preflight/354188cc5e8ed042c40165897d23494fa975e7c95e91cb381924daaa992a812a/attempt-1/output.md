REFORMULACION

- **Propósito:** que la vigencia cuente en kimun. Un hecho o regla no vigente en la fecha de consulta (deprecado, vencido, sobreescrito, o cuyo "vale mientras X" ya no se cumple) queda marcado con su porqué y no juzga ni es juzgado; las consultas aceptan una fecha ("como estaba en").
- **Resultado:** lectura de vigencia en una función pura (propiedades del hecho + fecha) en el componente dueño de las propiedades; filtrado de los grafos de datos y de formas antes del motor en `components/shacl`; opción de fecha y marcas en `q`, `declare about`, `declare sharing`, `check`, `validate-shapes`, `operational-value`; `declare add` expande ids abreviados o rechaza; ayuda y `docs/v2/06-superficies-y-cli.md` actualizados; tests de los casos 3a–3e y 1d–1f del prototipo.
- **Repo:** `/home/jp/proyectos/kimun`.
- **Límites:** fuera de alcance juzgar por contexto y choque como dato (corte 4), lo que pesa más y lo absoluto (corte 5), código de choque pendiente, esquema de la base y atributos de sentido o verdad. No vigente no equivale a falso.

AMBIGUEDADES

1. "el componente dueño de las propiedades, kimun.proposition.properties o el que corresponda": "o el que corresponda" obliga a inventar qué componente es el dueño real.
2. "docs/v2/drafts/diseno-contexto-como-propiedades.md §3, §4 (pasos 1 y 3) y §4.3 ejemplo 3": el encargo no dice qué contiene el borrador ni si debe tomarse como especificación vinculante; obliga a suponer que sus reglas son la fuente de verdad.
3. "los casos 3a a 3e y 1d a 1f son los tests de este corte": no se indica si esos casos existen tal cual en `metodologia.clj`; obliga a suponer su contenido y su forma de traducción a proyectos de prueba.
4. "la fecha de «deprecado» y de «sobreescrito por» es la publicación en que kimun vio esa propiedad": no define cómo se obtiene la publicación ni qué ocurre si la propiedad no tiene publicación registrada.
5. "«Vale mientras X» deja de valer cuando X deja de estar vigente o de decirse": no dice cómo se evalúa "dejar de decirse" ni cómo se representa X en kimun/validWhile; obliga a inventar el criterio.
6. "El componente command está cerca del tope de tamaño del lint: lo nuevo va en el componente dueño": no dice cuál es el tope ni qué hacer si el componente dueño no existe o está también cerca del tope.
7. "Las consultas y comprobaciones aceptan una fecha": no especifica el formato de fecha ni la zona horaria; obliga a inventarlo.
8. "declare add expande un id abreviado … si no nombra ninguna o nombra varias lo rechaza": no define cómo se resuelve un id abreviado ambiguo (prefijo que coincide con varias) ni cómo se mide "nombra" dentro de una forma.
9. "la ayuda (el «not yet» de que nada lee estas propiedades pasa a decir cuáles se leen y cuáles no)": no indica el texto esperado ni la lista definitiva de propiedades leídas.
10. "Done When": "deprecar la regla de QA" sobre "una copia del ejemplo": no identifica qué ejemplo ni qué regla concreta; obliga a elegirlos.

FUTURO

- Decidir el componente dueño de las propiedades y si sus reglas cumplen el tope de lint (decisión humana o nodo de diseño).
- Resolver si el borrador `diseno-contexto-como-propiedades.md` es vinculante.
- Definir formato y zona de fecha, y criterio de "dejar de decirse" (decisión de producto de JP).
- Definir reglas de desambiguación de ids abreviados (decisión de diseño).

DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas previstas:** el borrador de diseño §3, §4 (pasos 1 y 3), §4.3 ejemplo 3; `metodologia.clj`; el README del plan de grafo contextual; `docs/v2/06-superficies-y-cli.md`; componentes de propiedades, `command`, `shacl`, `declaration-files`.
- **Cambios previstos:** tests nuevos con los casos de vigencia (primero); función pura de vigencia en el componente dueño; filtro de grafos en `components/shacl` antes del motor; parámetro de fecha en los comandos nombrados; marcas de no vigencia en las salidas; expansión o rechazo de ids en `declare add`; texto de ayuda y documentación de superficies.
- **Dependencias:** resolución de ambigüedades 1, 4, 5, 7 y 8 antes de codificar; acceso al prototipo de investigación.
- **Validaciones futuras:** `scripts/test_jvm.sh` sobre los namespaces listados en Validation; `bb lint`; caso manual sobre copia del ejemplo: deprecar la regla de QA → `check` la descarta con motivo; consulta con fecha anterior la restituye; `declare add` con id abreviado escribe el completo o rechaza.
