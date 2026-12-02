# El modelo semántico del grafo en kimun: ontologías con nombres estándar y gramática Clojure

> **Diseño de kimun para la comparación que pidió el dueño.** Es independiente del diseño del
> agente de sldb, que no se leyó antes de escribir este.
>
> Borrador del coordinador (2026-11-30). Lo pidió el dueño a partir de onto-explorer
> (https://onto-explorer.codesupreme.ai/). Primero van sus palabras, textuales; el resto es diseño
> del coordinador. La evidencia está en `runs/research/2026-11-30-vocabularios/`:
> - los scripts;
> - `analysis.txt`;
> - las huellas sha256 de las fuentes, bajadas el 2026-11-30 de las URLs oficiales.

## 1. Palabras del dueño (2026-11-30)

Sobre cómo hacer conversar los vocabularios con lo que ya hay:

> «más que cuáles vocabularios, lo importante es cómo (¿entra a datalevin? ¿cómo se declaran? ¿son
> paquetes que se cargan? ¿se importan a clojure? ¿se declaran al vuelo o son parte de lo que está
> compilado?)»

Sobre literales, nombres y compilación:

> «1- si [literales tipados en el kernel], me sorprende que no lo hayamos tenido antes
> 2- si, pero creo que es más provechoso aprovechar el vocabulario estándar que ya existe (además de
> las "pseudo-estructuras_de_datos" como el subclass y properties). La consecuencia es que "los
> nombres" van a ser compatibles pero "la gramática" va a ser clojure. Revisa en profundidad todos
> los vocabularios que existen ahí y veamos cómo armar un "ecosistema" que funcione bien y permita
> aprovechar esos namespaces. recuerda igual que el vocabulario "generador" es y debe seguir siendo
> (RAB)
> 3- creo que si la conversión a clojure se va a hacer cada vez, me hace mucho más sentido dejarlo
> compilado desde antes. Igual, esto nos abre la puerta a introducir la lógica de "compilar
> ontologías" en kimun»

Sobre la herencia por puntos, el coordinador había dicho que no heredaba. El dueño preguntó:

> «¿por qué no hereda? ¿hay alguna parte que diga que tiene que ser así? ¿en qué dirección se
> hereda?»

**Transmitido por el agente de sldb**, por encargo del dueño. No son palabras textuales del dueño;
el registro está en `~/proyectos/SLDB_1/sala/2026-11-25-planificacion/sldb.md`, entradas del
2026-11-30:

- sldb y kimun son documentos y grafos: los documentos tienen modelo (plantilla y campos) y el
  grafo no.
- El modelo del grafo es una ontología con lenguaje estándar: clases y propiedades
  (RDFS/OWL/SKOS), comprobación con SHACL, consulta con SPARQL y procedencia con PROV-O.
- «Va en el kernel, no en una librería, y tiene que ser parte de los plugins y previo a ellos»:
  un plugin declara primero su ontología, y sus modelos de documento son proyección de esas
  clases.
- Se diseña por separado en kimun y en sldb, y después se comparan. Como tarea va después del
  refactor y antes del rediseño de comandos.

**Sobre la herencia por puntos.** No había fuente para lo que dijo el coordinador. El dueño había
dicho el 2026-11-15:

> «`UI.view.dashboard` también aparece bajo `UI.view`»

y `kimun.kernel.graph.types/matches-term?` ya hace que la pertenencia suba. La herencia por puntos
es `rdfs:subClassOf`.

## 2. Lo que hay en los vocabularios (medido)

| Vocabulario | Tripletas | Clases | Propiedades | Lo que pide además de `(R A B)` entre términos |
|---|---|---|---|---|
| RDF | 127 | 7 | 9 | listas (`rdf:List`) |
| RDFS | 87 | 6 | 9 | nada |
| OWL | 450 | 26 | 49 | expresiones de clase, restricciones, listas |
| SKOS | 252 | 4 | 28 | textos con idioma; transitivas y simétricas |
| Dublin Core Terms | 700 | 22 | 55 | fechas; `rangeIncludes` (26) |
| FOAF | 631 | 15 | 68 | textos; 12 propiedades inverso-funcionales |
| PROV-O | 1146 | 31 | 70 | `dateTime` (5 propiedades); patrón calificado (14 `qualified*`); 13 cadenas de propiedades; 8 axiomas anotados |
| OWL-Time | 1296 | 20 | 58 | 22 propiedades de dato (decimal, date, dateTime, duration, gYear…); 54 restricciones |
| ORG | 748 | 9 | 35 | inversas (16); `hasKey`; una cadena |
| DCAT 3 | 1695 | 9 | 39 | textos en varios idiomas (1350); 1 cadena |
| ODRL 2.2 | 2157 | 29 | 73 | 214 conceptos SKOS; 58 individuos; uniones (16); 41 disjunciones |
| QUDT | 2150 | 67 | 172 | 239 restricciones; 54 propiedades de dato; valor con unidad mediante un nodo intermedio (`QuantityValue`) |
| SIOC | 669 | 14 | 91 | 43 inversas; 13 propiedades obsoletas |
| GeoSPARQL 1.0 | 518 | 3 | 34 | literales de geometría (WKT, GML) |
| schema.org | 17 515 | 1016 | 1694 | 836 de 1537 propiedades admiten un literal; `domainIncludes`/`rangeIncludes` (no `rdfs:domain`); 95 `supersededBy` |

**Quién usa a quién.** SKOS y Dublin Core son el centro. OWL-Time, DCAT, ODRL, GeoSPARQL y
schema.org usan SKOS cientos de veces, y casi todos usan Dublin Core. Les siguen FOAF y PROV. Hay
tres dependencias que no estaban en la lista:
- Dublin Core Elements 1.1, que usan GeoSPARQL (162 veces) y Dublin Core Terms (46);
- vCard, que usan DCAT, ODRL y schema.org;
- VANN.

## 3. La idea central: RDF ya es `(R A B)`

Una tripleta RDF `(sujeto predicado objeto)` es una proposición `(R A B)` con R = predicado,
A = sujeto y B = objeto. Las «pseudo-estructuras de datos» (`rdfs:subClassOf`, `rdfs:domain`,
`owl:inverseOf`, …) no son una gramática aparte: son tripletas cuyo predicado es un término de RDFS
u OWL.

En kimun son proposiciones de relaciones que vienen de contextos llamados `rdfs` y `owl`:

```clojure
(rdfs/subClassOf foaf/Person foaf/Agent)
(rdfs/range dcterms/creator dcterms/Agent)
(owl/inverseOf org/hasMember org/memberOf)
```

El generador sigue siendo `(R A B)`. No hace falta ninguna forma de aridad mayor. Todo lo n-ario de
los vocabularios ya está reducido a tripletas mediante nodos intermedios: las restricciones de OWL,
el `QuantityValue` de QUDT y el patrón calificado de PROV. kimun ya tiene esos nodos intermedios:
- **una proposición puede ser término de otra:** `{:proposition id}` en
  `kimun.kernel.graph.types/node-kind`;
- **la identidad por contenido:** `kimun.kernel.base.canon`.

**Nombres compatibles, gramática Clojure.** Cada término conserva su IRI y su prefijo
convencional. Las formas propias de kimun pasan a ser azúcar que se expande a proposiciones con
nombres estándar:

| Forma de kimun hoy | Se expande a |
|---|---|
| `(relation r "doc")` | `(rdf/type ctx/r rdf/Property)` y `(rdfs/comment ctx/r "doc")` |
| `(type-of x T)` | `(rdf/type x T)` |
| `(def-type T {…})` | `(rdf/type T rdfs/Class)` y la forma (la restricción sobre lo anclado) como datos; es de la familia de SHACL |
| jerarquía por puntos | `(rdfs/subClassOf UI.view.dashboard UI.view)`, calculada |
| `^{:by …}` y `:how` | PROV: `prov/wasAttributedTo`; observada = generada por una lectura (`prov/wasGeneratedBy`) |
| `^{:replaces …}` | `prov/wasRevisionOf`; en vocabularios, `owl:deprecated` y `schema:supersededBy` |
| contexto (`ns`) | grafo con nombre |

**El compilador existe (2026-12-01, tarea `task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida`).**
`kimun.lib.rdf.turtle/compile-db` proyecta una sesión (un valor de `kimun.kernel.graph.db`) a
Turtle o TriG, y `compile-nquads` a N-Quads ordenados, la referencia simple con la que se
compara. Sus reglas son datos públicos, `kimun.lib.rdf.turtle/rules`: cada proposición es una
tripleta en el grafo con nombre `urn:kimun:context:<contexto>`; `type-of` es `rdf:type`;
`relation` es `rdf:Property` con `rdfs:comment`; `def-type` es `rdfs:Class` (la forma queda en
`:lost`, es de SHACL); la procedencia va por reificación en `urn:kimun:context:kimun.provenance`
(`kimun:how`, `prov:wasAttributedTo`, `prov:wasGeneratedBy` para lo observado,
`prov:wasRevisionOf` para `:replaces`); los literales tipados son XSD. Las reglas de IRI y su
inversa `iri->ref` están en `kimun.lib.rdf.iri`; el IRI de un contexto sale de su `ns`
(`(ns vocab.prov {:iri "…"})`, guardado con la operación `:def-context` de
`kimun.kernel.graph.db`). Lo que no tiene regla va a `:lost` como `{:what :id :reason}`. La
salida es determinista (mismos bytes con la misma sesión) y se comprueba de vuelta con
`(export-rdf-check)`, que la lee con rdflib en el adaptador de larga vida `adapters/semantic/`
(`kimun.lib.rdf.process`) y la compara por isomorfismo de grafos.

## 4. Qué le falta a kimun (kernel)

1. **Literales tipados.** Ya decidido por el dueño.
   - Hoy un literal es string, número, keyword o booleano, sin tipo.
   - Hace falta valor más tipo XSD: `date`, `dateTime`, `duration`, `decimal`, `gYear`,
     `nonNegativeInteger`, `anyURI`, entre otros. También textos con idioma (`"…"@es`).
   - En la gramática van como literales de Clojure: `#inst` para `dateTime`, números y strings
     nativos. El resto va como literales con tag: `#xsd/duration "P3D"`, `#xsd/date "2026-11-30"`,
     `#lang/es "creador"`.
   - Toca `kernel.graph.db`, `kernel.base.canon` (bytes canónicos, `bb oracle`) y el esquema de
     Datalevin (`:prop/b` hoy es ref).
   - **Ya existe (2026-11-30, tarea `task-literales-tipados-y-textos-con-idioma-en-el-kernel`).**
     Un literal tipado es `{:literal "<forma léxica>" :datatype "xsd:<tipo>"}` y un texto con
     idioma `{:literal "<texto>" :lang "<etiqueta BCP 47>"}`; los valida
     `kimun.kernel.graph.literal` con las expresiones regulares de XSD 1.1 (sin calendario), y una
     forma inválida es `:graph/bad-literal`. Tipos: `string`, `boolean`, `integer`,
     `nonNegativeInteger`, `decimal`, `double`, `date`, `dateTime`, `dateTimeStamp`, `time`,
     `duration`, `gYear`, `gYearMonth`, `anyURI`. Los lectores de la sesión y de las
     declaraciones leen `#xsd/<tipo>`, `#lang/<etiqueta>` e `#inst` (este como `xsd:dateTime`,
     con el texto tal como se escribió). `canon` no cambió: el mapa ya cabía en su subconjunto y
     `bb oracle` lo comprueba sin cambios. Datalevin no necesitó cambiar `:prop/b`: la entidad
     del literal lleva `:literal/lexical`, `:literal/datatype` y `:literal/lang`. Un número de
     Clojure sigue siendo un escalar sin tipo, y los ids existentes no cambiaron.
2. **Términos anónimos con identidad por contenido.** Son los blank nodes de RDF: 717 en QUDT,
   193 en OWL-Time, 165 en PROV. Una expresión como `(owl/Restriction {:onProperty p
   :allValuesFrom C})` se compila a un término cuyo id es la huella canónica de su forma. Así la
   compilación es determinista y dos ontologías que dicen lo mismo producen el mismo nodo.
3. **Colecciones como valor de B.** Los `unionOf` y `oneOf` usan `rdf:List`. En la gramática van
   como vector (`(owl/unionOf X [A B C])`), y el export lo despliega en `rdf:first`/`rdf:rest`.
4. **IRI por contexto.** Va en la metadata del `ns`: `(ns vocab.prov {:iri "http://www.w3.org/ns/prov#"})`.
   El IRI de un término se calcula con el contexto y el nombre local, que ya están en Datalevin
   (`:rel/context`, `:rel/local`).

## 5. El ecosistema

### 5.1 Capas

**Dónde vive el código, según lo que pidió el dueño («va en el kernel»):**

- **Grafo** (`kimun.kernel.graph`) guarda la ontología como lo que es, proposiciones. Gana los
  literales tipados, los términos anónimos y las colecciones de §4, y además
  `kimun.kernel.graph.ontology`. Ese namespace trae la gramática semántica compilada: `rdf`,
  `rdfs`, `owl`, `xsd`, `sh` (SHACL), `prov` y `kimun`, que es el vocabulario propio con sus
  equivalencias. El kernel deja de ser un grafo sin modelo: su modelo es RDFS/OWL. Sigue sin saber
  de qué trata el proyecto, porque eso lo declaran las ontologías de la capa de dominio.
- **Consulta** (`kimun.kernel.query`) gana las reglas de RDFS y OWL RL (las consecuencias
  calculadas de §5.5) y la evaluación de formas SHACL (§5.6).
- **Acción** usa SHACL como condición para rechazar escrituras, cuando un proyecto lo adopta.
- **Los paquetes** (`resources/kimun/vocab/*.clj`) son datos que se cargan, no código del kernel.
  Pero el mecanismo que los resuelve y carga sí es del kernel, en Grafo, porque un plugin lo
  necesita antes de existir (§5.8).

Consecuencia para `check_rings`: ningún cruce nuevo. Las librerías y los plugins requieren
`kernel.graph.ontology` como cualquier otro módulo del kernel.

| Capa | Contextos | Cuándo se carga |
|---|---|---|
| **Gramática semántica** (kernel, compilada dentro de kimun) | `rdf`, `rdfs`, `owl`, `xsd`, `sh`, `prov`, y `kimun` (el vocabulario propio de kimun, con sus equivalencias a PROV y RDFS) | siempre |
| **Centro** | `skos`, `dcterms`, `dc` (elementos 1.1), `foaf` | cuando alguien los requiere |
| **Dominio** | `time`, `org`, `dcat`, `odrl`, `qudt`, `sioc`, `geo`, `vcard`, `vann`, `schema` | cuando alguien los requiere |
| **Del proyecto** | ontologías que trae un proyecto, compiladas a `kimun/vocab/*.clj` | al cargar la sesión del proyecto |

Las capas siguen el grafo de dependencias medido en §2. `schema` carga `skos`, `dcterms`, `dcat`,
`prov`, `foaf` y `vcard` porque los requiere, igual que hoy entre archivos de `kimun/*.clj`.

### 5.2 Cómo se declara y se usa

Cada vocabulario es un contexto Clojure compilado: `resources/kimun/vocab/<prefijo>.clj`. Su `ns`
lleva el IRI, la fuente, la huella de la fuente y la versión del compilador. Un proyecto lo usa con
el mecanismo de importación que ya existe (`load-sources!`,
`src/kimun/lib/session/session.cljc`):

```clojure
(ns mi-proyecto.clinica
  (:require [vocab.prov :as prov]
            [vocab.schema :as schema]
            [vocab.time :as time]))

(rdfs/subClassOf Paciente schema/Patient)
(prov/wasAttributedTo (at "fichas/2026-11-30.md" {:heading "Visita"}) enfermera-kim)
(prov/generatedAtTime (at "fichas/2026-11-30.md" {:heading "Visita"}) #inst "2026-11-30T10:12:00Z")
```

> Nota (2026-12-01, tarea `task-nombres-canonicos-con-skos-y-namespace-por-store`): además de los vocabularios compilados, `resources/kimun/vocab/canon.clj` (`vocab.canon`, `{:iri "urn:kimun:canon:"}`) provee los 16 nombres canónicos iniciales (`creator`, `contributor`, `publisher`, `title`, `description`, `created`, `modified`, `identifier`, `subject`, `license`, `label`, `comment`, `Person`, `Organization`, `Agent`, `Document`) unidos con `skos:exactMatch`/`skos:closeMatch` a los vocabularios medidos por `(vocab-overlaps)`. Pueden escribirse sin prefijo en `kimun/*.clj` (resolviendo a `vocab.canon/<n>` salvo sombra local `:canon/shadowed`). Cada store puede declarar `(store-namespace <prefijo> {:iri "…"})` y `(store-link <prefijo> {:iri "…"})` (como `kimun/namespace.clj`), que `kimun.kernel.base.ref` (`ns:nombre`), `kimun.lib.rdf.iri` y `(resolve-ref)` resuelven entre stores.

### 5.3 Entra a Datalevin como todo lo demás

Va de la declaración a `kernel.graph.db` y de ahí a la sincronización. El esquema de Datalevin
sigue siendo fijo y genérico: una propiedad de schema.org es una fila de `:rel/*`, no un atributo
nuevo.

Para que cargar `schema` (17 500 tripletas) no cueste cada vez, la compilación deja dos salidas:
- el `.clj`, que es la fuente que se lee, se revisa y se versiona;
- un `.edn` con las proposiciones ya expandidas, que es una caché derivada que se carga directo y
  se rehace si cambia la huella del `.clj`.

### 5.4 Compilar ontologías

`kimun vocab compile <fuente.ttl|.rdf|.owl> --prefix <p>` hace cuatro cosas:

1. **Lee la fuente.** Es un adaptador periférico en Python con rdflib, como permitió el dueño el
   2026-11-16 para lo periférico.
2. **Escribe el contexto `.clj`.** Es determinista: términos ordenados, nodos anónimos por huella,
   y cada forma con su origen.
3. **Comprueba volviendo** (principio 2): compila, carga, exporta a Turtle y compara contra la
   fuente por isomorfismo de grafos. Lo que no vuelve se informa como pérdida, igual que el export
   a specIR.
4. **Ancla el `.clj` a su fuente por huella.** Si la fuente cambia, Sostén lo marca y se
   recompila.

Los vocabularios del anillo base y del centro vienen ya compilados con kimun. Las ontologías de un
proyecto se compilan una vez y se versionan en el proyecto. Nadie convierte en cada carga.

### 5.5 Qué significa cada axioma

> Nota (2026-12-01, tarea `task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador`): `(reason)` / `(reason {:profile :rdfs|:owlrl})` ejecuta la clausura deductiva mediante `owlrl` en el adaptador Python (`owlrl.DeductiveClosure`, sin tripletas axiomáticas) sobre la proyección TriG e inserta lo inferido en `kimun.reasoned` como `:calculated` `:by "owlrl <versión>"` (rehecho desde cero en cada corrida), excluyendo lo rechazado con `(correct! prop-id motivo)`. Desviación deliberada documentada: en lugar de cargar `vocab.{rdf,rdfs,owl,prov,sh}` en cada sesión viva (limitación de 511 B de índices únicos en Datalevin LMDB y contratos de sesión vacía), la capa gramatical se superpone en memoria (`kimun.lib.rdf.reason/grammar-db`) durante el razonamiento y la validación SHACL. La jerarquía por puntos deja de vivir como convención ad-hoc en `kimun.kernel.graph.types` y pasa a `kimun.kernel.graph.hierarchy` materializada al cargar proyectos como `(rdfs/subClassOf child parent)` `:calculated` `:by "kimun dotted-hierarchy"`, con cierre reflexivo-transitivo `subclass*` en `kimun.kernel.query.datalog`.

Esta parte es la que más importa para no romper los principios.

| Axioma | Efecto en kimun |
|---|---|
| `subClassOf`, `subPropertyOf`, `equivalentClass`/`Property`, `inverseOf`, `TransitiveProperty`, `SymmetricProperty`, `propertyChainAxiom`, `rdfs:domain`, `rdfs:range` | **Consecuencias calculadas** (principio 6): reglas Datalog del perfil OWL RL en Consulta. Sin autoridad, se rehacen, y Sostén las baja si cae lo que las sostiene. |
| `schema:domainIncludes`, `rangeIncludes` | **Propuestas**, no consecuencias: schema.org dice «puede», no «es». Un hook de Acción con efecto «proponer» las ofrece. |
| restricciones, cardinalidad, `disjointWith`, `hasKey`, inverso-funcional | **Comprobaciones**: dan hallazgos. Solo rechazan una escritura si el proyecto adopta un hook con ese efecto (principio 4). |
| `owl:deprecated`, `supersededBy` | `:replaces`: lo viejo queda dicho, con el reemplazo encima (principio 7). |
| `rdfs:label`, `comment`, `skos:prefLabel` | Textos con idioma; los usan las vistas y la paleta. |

**Herencia por puntos.** `UI.view.dashboard` bajo `UI.view` es `rdfs:subClassOf`, calculada:
- la pertenencia sube: lo que es `dashboard` aparece como `view`;
- lo que vale para el padre baja, por `rdfs:domain` y `range` y por las comprobaciones.

### 5.6 Comprobar: SHACL escrito en Clojure

> Nota (2026-12-01, tarea `task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador`): `vocab.sh` se compila desde W3C `shacl.ttl` como paquete de Anillo 1. `def-type` proyecta `<T.shape>` (`sh:NodeShape`, `sh:targetClass <T>`) con propiedades deterministas de `kimun:text` y `kimun:kind`, y `(sh/NodeShape S {sh/targetClass ... sh/property [...]})` se soporta directo en Clojure. `(validate-shapes)` valida mediante `pyshacl` (`kimun.lib.rdf.shapes`) devolviendo hallazgos `sh:ValidationResult` mapeados a refs de Kimun; `(check-types)` y `(type-report)` añaden `:shacl` preservando las claves previas para `kimun-web`. Una forma nunca bloquea escrituras por sí sola: un hook `:before-write` `:reject` puede invocar `(shape-violations ctx shape-name)` sobre el texto candidato.

`def-type` ya es una forma con restricciones: patrón, no vacío, largo mínimo
(`kimun/architecture.clj`). Pasa a escribirse con los nombres de SHACL, y la gramática sigue
siendo Clojure:

```clojure
(sh/NodeShape TareaShape
  {sh/targetClass desk/Tarea
   sh/property [{sh/path dcterms/title   sh/minCount 1 sh/datatype xsd/string}
                {sh/path prov/wasAttributedTo sh/minCount 1 sh/class prov/Agent}
                {sh/path desk/estado sh/in [desk/abierta desk/activa desk/cerrada]}]})
```

- Una forma es un término anónimo por huella (§4.2) con sus proposiciones.
- Evaluarla es una consulta, en Consulta.
- Un resultado es un hallazgo, con `sh:ValidationResult` como nombre.
- Solo rechaza una escritura si un hook de Acción la usa como condición.
- Las restricciones que kimun ya tiene sobre lo anclado (`:pattern`, `:min-length`) se mapean a
  `sh:pattern` y `sh:minLength`.

### 5.7 Consultar: SPARQL en la entrada, Datalog adentro

> Nota (2026-12-01, tarea `task-sparql-por-un-motor-existente-sobre-la-proyeccion-a-turtle`): por decisión del dueño, SPARQL no se traduce a Datalog. `(sparql "<consulta>")` y `kimun sparql` evalúan `SELECT`, `ASK`, `CONSTRUCT` y `DESCRIBE` en solo lectura mediante `pyoxigraph` sobre la proyección TriG de la sesión (`kimun.lib.rdf.sparql`, con caché por SHA-256 en el adaptador) y devuelven `:looked` con `:projected-at`, `:contexts`, `:triples`, `:engine` y `:lost`. La sección original de abajo queda como antecedente descartado.

- Consulta sigue con un solo lenguaje: el Datalog de `kimun.kernel.query.datalog`, en gramática
  Clojure.
- SPARQL entra como cara, no como segundo lenguaje: un traductor recibe SPARQL (SELECT, ASK y
  CONSTRUCT, con patrones básicos, OPTIONAL, FILTER y UNION) y lo compila a Datalog.
  - Sirve para que las herramientas de RDF consulten kimun.
  - La respuesta dice hasta dónde miró, igual que toda consulta (principio 8).
- Las rutas de propiedades de SPARQL (`p+`, `p*`) se compilan a reglas recursivas de Datalog.

Así se cumplen las dos cosas: nombres estándar, gramática Clojure, y un solo lenguaje interno.

### 5.8 Plugins: primero la ontología, los modelos de documento son su proyección

Es lo que pidió el dueño, y resuelve la pieza que bloquea retirar `kimun.legacy`: hoy los
descriptores de modelo viven en el store viejo.

1. **Un plugin declara su ontología antes que nada.** `def-plugin` gana `:ontology`, que nombra
   un contexto de vocabulario: uno de los paquetes de kimun o uno del propio plugin, en
   `kimun/vocab/`. La sesión carga y comprueba esa ontología antes de evaluar el plugin. Un plugin
   sin ontología declara la suya vacía, pero la declara. La regla «previo a los plugins» queda así
   escrita en el orden de carga.
2. **Un modelo de documento es una proyección de una clase.** La plantilla y los campos de un
   modelo de documento se derivan de:
   - una clase (`rdfs:Class`);
   - su forma SHACL, que da los campos: cada `sh:property` es un campo, con `sh:path` como
     nombre, `minCount` como obligatorio y `datatype` o `in` como tipo o valores;
   - reglas de proyección declaradas: orden, títulos y dónde va cada campo en el Markdown.

   Esa proyección dice sus reglas, qué conserva y cómo se comprueba volviendo (principio 2),
   igual que las vistas y el export. Leer un documento con modelo produce proposiciones
   observadas con las propiedades de la clase. Escribirlo usa `kernel.projection.write`.
3. **Consecuencia para `kimun.legacy`.** El registro archivo → documento → modelo es
   `(rdf/type (at "…") desk/Tarea)` o `(isa (files "desk/tasks/*.md") desk/Tarea)`. El descriptor
   es la clase con su forma. `fields set` es escribir la proyección. Con esto el §5 de
   `diseno-kernel-en-modulos.md` tiene reemplazo para las tres piezas que faltaban.
4. **Para deskops**, el criterio de listo del dueño: TaskDoc, ReviewDoc y los demás modelos de
   sldb se compilan a clases con formas SHACL (`desk/Tarea` y las otras), con nombres estándar
   donde calzan:
   - el autor de una revisión es `prov/wasAttributedTo`;
   - las fechas son `dcterms/created`;
   - las dependencias son `dcterms/requires`;
   - el estado es un `skos/Concept` de un esquema.

**Nota del 2026-12-02: implementado en `kimun.lib.models.projection` y `kimun/desk.clj`.**
Tarea `task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl`:

- `(def-projection Nombre {:class C :shape S :template T :fields {rel {:key k :placement :frontmatter|:title|:section ...}}})` queda en la sesión y valida paridad bidireccional con los `sh:property` de `S` (`:projection/field-mismatch`).
- Al abrir o recargar la sesión, los archivos enlazados via `(isa (files "...") C)` se ingieren en dos pasadas como proposiciones `:observed` (`:by "projection <Nombre>"`) resolviendo referencias `id` -> `at:` y conceptos SKOS, y el SDK expone `(projection-rules Name)`, `(projection-report)` y `(write-projection! path fields opts)` sobre `kernel.projection.write`.
- `kimun/desk.clj` declara `desk/Task` (con 7 subclases) + `desk/TaskShape` (`TaskDoc`) y `desk/Review` + `desk/ReviewShape` (`ReviewDoc`) reusando `dcterms` y `prov`.

### 5.9 Proponer con juicios tipados (TypeSafe / Jev)

Esta sección se agregó el 2026-11-30, después de escribir el diseño. El dueño invocó
`/typesafe-ai` y aprobó sumarla. Se basa en las docs de https://docs.typesafe.ai, leídas ese día.

- **El problema.** onto-explorer busca palabras clave («finds words, not meaning»). El paso de
  proponer pide significado.
- **Qué es Jev.** Devuelve juicios tipados con probabilidades: Choice entre opciones (máximo 255),
  Noul (probabilidad de sí) y Score. Se llama por HTTP (`POST /v1/systemone`) y sirve desde
  Babashka.

Usos, en orden:

1. **Equivalencias.** kimun arma los candidatos en código: etiquetas de los vocabularios
   compilados, más compatibilidad de dominio y rango por Datalog. Jev hace un Noul por par:
   «¿`autor-de` significa lo mismo que `dcterms:creator`?», con el docstring y los usos como
   estado.
2. **Clase de una parte anclada.** Se desciende por `rdfs:subClassOf` con un Choice por nivel y
   búsqueda por haz. schema.org tiene 1016 clases, así que no cabe en un solo Choice.
3. **Campos de un modelo de documento.** Árboles da las partes candidatas y Jev elige cuál es el
   valor de cada `sh:path`. Elige, no genera.

Reglas:

- Todo lo que produce entra como `:proposed`, con la probabilidad como dato y autor «Jev
  <versión>». Una persona lo declara o lo descarta: es el efecto «proponer» de Acción.
- Los umbrales viven en código. Si cambia lo juzgado, Sostén marca la propuesta y se vuelve a
  pedir.
- Va como adaptador periférico detrás de un puerto, nunca en el kernel. Mandar contenido del
  proyecto a un servicio externo exige permiso explícito por proyecto, y la credencial queda del
  lado del servidor.
- Depende del corte 2 (el compilador) y del módulo Acción.

**Nota del 2026-11-30: el mecanismo está listo; el adaptador real queda pendiente.**
Tarea `task-politica-de-aportes-de-modelos-y-propuestas-persistidas`. Lo que existe:

- Un aporte es `{:r :a :b :by "<modelo> <versión>" :why :probability}` y entra por
  `(contribute! aporte)`. Su relación tiene que estar declarada.
- La política es un hook `:decide` sobre el evento `:contribution`, uno solo por proyecto. Decide
  `:accept`, `:propose` o `:discard`. Sin política, o si su `:when` no responde, el aporte queda
  propuesto.
- Las propuestas y todas las decisiones (propuesto, aceptado solo, descartado solo, aceptado,
  descartado, reemplazado) quedan en `kimun/contributions.edn`. Es un registro versionado,
  sobrevive a `reload!` y `(contribution-log)` lo devuelve como datos de aprendizaje.
- El puerto es `kimun.kernel.ports.contributor/Contributor`. Su único adaptador es
  `kimun.ops.contrib/stub-contributor`, con aportes fijos leídos de un `.edn`.

No hay ninguna llamada a Jev ni a un LLM. Falta el adaptador real, con el permiso por proyecto
para mandar contenido afuera. Los umbrales todavía no se aprenden solos.

## 6. Qué no se hace

- Exigir un vocabulario para entrar (principio 5).
- Un razonador OWL DL completo. Basta el perfil RL como reglas Datalog, porque es el que da
  consecuencias calculables y explicables.
- Copiar curadurías de terceros, como los textos de onto-explorer. Los vocabularios se compilan
  desde sus specs oficiales.

## 7. Decisiones abiertas para el dueño

1. **Nombre de los contextos.** La propuesta es `vocab.<prefijo>`, con el prefijo convencional
   (`vocab.prov` con alias `prov`), o el IRI al revés.
2. **Autor de lo compilado.** La propuesta es firmar con el autor del vocabulario (`:by "W3C
   PROV-O 2013"`), `:how :observed` y el origen «compilado por kimun desde <fuente> <sha256>».
3. **Qué parte de OWL entra a las reglas.** La propuesta es RDFS más OWL RL. Las cadenas de
   propiedades (13 en PROV) entran, porque son Datalog directo.
4. **Lector de RDF.** La propuesta es Python con rdflib como adaptador periférico. La alternativa
   es la gramática de Turtle en el pod de tree-sitter, que no cubre RDF/XML (FOAF, SKOS, SIOC y
   GeoSPARQL vienen en RDF/XML).
5. **SPARQL.** La propuesta es que entre como cara traducida a Datalog, sin un segundo lenguaje
   interno. La alternativa es que Consulta adopte SPARQL como su lenguaje y Datalog quede como
   motor.
6. **Contra qué se proyecta un modelo de documento.** La propuesta es la clase más su forma SHACL.
   La alternativa es solo la clase, con dominio y rango: alcanza para nombrar campos, pero no para
   decir cuáles son obligatorios.

## 8. Cortes posibles, si el dueño los aprueba

1. **Kernel.** Literales tipados y textos con idioma, términos anónimos por huella, colecciones
   como B y el IRI por contexto. Va con el ajuste de `canon` y de `bb oracle`.
2. **Compilador.** `kimun vocab compile` con la comprobación de ida y vuelta, y los quince
   vocabularios compilados en `resources/kimun/vocab/`, más `dc`, `vcard` y `vann`.
3. **Reglas.** RDFS y OWL RL como consecuencias calculadas en Consulta. Las formas propias de
   kimun se expanden a nombres estándar, y la jerarquía por puntos pasa a ser `rdfs:subClassOf`.
4. **SHACL.** Las formas en Clojure y su evaluación en Consulta, con `def-type` expresado como
   forma.
5. **Plugins con ontología.** `def-plugin` con `:ontology`, el orden de carga y los modelos de
   documento como proyección de clase y forma. El primer caso son los modelos de deskops, y esto
   desbloquea retirar `kimun.legacy`.
6. **Salida y entrada.** El export a Turtle con PROV, SPARQL traducido a Datalog, y las
   propuestas de `domainIncludes` por un hook. Las propuestas dependen del módulo Acción.

Orden: 1 y 2 en paralelo, porque no se tocan; después 3, 4 y 5; al final 6. En el orden del
dueño, todo esto va después de cerrar el refactor y antes del rediseño de comandos.
