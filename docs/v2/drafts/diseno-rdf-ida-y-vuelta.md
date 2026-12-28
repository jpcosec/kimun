---
estado: borrador
posee: diseño y medidas del nodo L2a del plan del grafo contextual, cómo un grafo RDF cualquiera queda escrito en kimun y vuelve igual
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, docs/v2/drafts/bateria-lenguajes-formales.md, docs/v2/drafts/decisiones-pendientes.md, runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta/]
al: 2026-12-28
---

# Cómo un grafo RDF cualquiera queda escrito en kimun y vuelve igual (L2a)

> Borrador de diseño (2026-12-28, `task-disenar-y-medir-como-un-grafo-rdf-cualquiera-queda-escrito-en-kimun-y-vuelve-igual`).
> No es autoridad y no cambia código. Cubre el nodo L2a del plan
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`). Fuera: el nivel 3 de
> cualquier lenguaje, y dos decisiones que son del dueño y aquí solo se presentan con sus opciones
> medidas: si un mismo nombre en dos contextos es el mismo término (§5) y de dónde cuelga un
> contexto (§7).
> **Medido** quiere decir que hay un comando y una salida en
> `runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta/` (§13), sobre el commit `1e55ebe0`;
> lo demás es lectura del código, con ruta y línea, y se dice. Ninguna opción se probó cambiando
> el producto: los scripts llaman a las funciones del producto y sustituyen, dentro de su propio
> proceso, la función que cada opción cambiaría.

## 0. Lo mínimo para leer esto en frío

**RDF** escribe el conocimiento como afirmaciones de tres partes, *sujeto predicado objeto*. Cada
cosa se nombra con una dirección global, un **IRI** (`http://example.org/ana`), y la misma
dirección es la misma cosa en cualquier archivo del mundo. Un conjunto de afirmaciones es un
**grafo**; un archivo puede traer varios grafos, cada uno con su nombre, que también es un IRI.

**kimun** escribe el conocimiento como proposiciones `(R A B)` dentro de un **contexto**: `R` es
la relación, `A` y `B` las cosas relacionadas. Un contexto es un archivo de declaraciones con su
`(ns …)`. Una relación tiene que estar **declarada** (`(relation knows "conoce a")`) antes de
usarse como `R`.

**El traductor** de RDF a proposiciones es uno solo: `kimun.vocabulary.compiler`, el que usa
`kimun vocab compile`. Se escribió para traducir *vocabularios* (FOAF, PROV, schema.org): un
archivo, un grafo, un espacio de nombres, y cada predicado declarado como propiedad dentro del
mismo archivo. **El export** hace el camino inverso (`kimun.rdf.turtle`, `kimun export-rdf`).

**La batería** (`kimun languages`) pregunta, por lenguaje formal, si el caso entero queda escrito
como proposiciones (nivel 1) y si vuelve al lenguaje sin perder ni agregar (nivel 2). Su caso de
RDF es este archivo (`resources/kimun/battery/rdf/dataset.trig`), que se usa de ejemplo en todo el
borrador:

```turtle
@prefix ex: <http://example.org/> .
ex:g1 {                                  # un grafo llamado http://example.org/g1
  ex:ana ex:knows ex:beto .
  ex:ana ex:age "42"^^xsd:integer .
  ex:ana ex:address _:home .             # _:home es un nodo sin nombre
  ex:beto ex:address _:home .
  _:home ex:city "Temuco" .
}
ex:g2 {                                  # otro grafo
  ex:ana ex:knows ex:beto .              # la misma afirmación, a propósito
  ex:ana ex:greeting "hola"@es .
  ex:ana ex:steps ( ex:one ex:two ex:three ) .
}
```

Son 14 afirmaciones para RDF: 8 «propias» y 6 que son las celdas de la lista `( one two three )`,
que kimun guarda como un solo valor ordenado. Nadie en el archivo dice que `ex:knows` sea una
propiedad: en RDF no hace falta.

## 1. Lo que dicen las medidas

1. **El hallazgo se reproduce**, y son tres defectos distintos con tres causas distintas (§2).
   RDF falla los niveles 1 y 2; OWL RL falla los dos por el primero de los tres.
2. **Defecto 1, predicados sin declarar. Hoy no se escriben por una decisión del dueño, no por un
   descuido**: «un término solo puede ir en esa posición [`R`] si está declarado como propiedad»
   (2026-12-01, ratificada el 2026-12-12; §3.2). El grafo de kimun la hace cumplir: una
   afirmación con la cabeza sin declarar no se lee (medido, §3.2).
3. **Se puede cumplir esa decisión y escribir el caso entero**: que el traductor declare la
   relación cuando el predicado es del espacio de nombres del propio archivo (opción `1a`). RDF
   mismo dice que un predicado usado es una propiedad, y la implementación de referencia lo
   deduce (medido, §3.3). Con `1a` OWL RL pasa los dos niveles y RDF escribe 8 de 8.
4. **`1a` no cambia ni una línea de los 22 vocabularios que kimun trae** (33.272 afirmaciones
   recompiladas): en ninguno hay un predicado propio sin declarar. Lo que sus fuentes pierden hoy
   por predicado sin declarar (276 afirmaciones) es de espacios de nombres ajenos, que es otra
   opción (`1b`) y otra decisión (§3.4).
5. **`1a` sí rompe cuatro tests de la batería, y dos de ellos son controles negativos** (SKOS y
   SHACL) que hoy comprueban justamente que una afirmación con predicado sin declarar queda
   fuera. Hay que reescribirlos con otra pérdida real (§8).
6. **Defecto 2, un término por contexto.** Hoy `ex:ana` son dos términos (`vocab.g1/ana` y
   `vocab.g2/ana`) y preguntar por uno trae solo las 3 proposiciones de su grafo. Con el término
   nombrado por su espacio de nombres (`2a`) es uno, con las 6 proposiciones repartidas en sus
   dos contextos, y la misma afirmación en los dos grafos sigue siendo dos proposiciones. `2a` no
   inventa una regla: es lo que kimun ya hace con `foaf/Person` (§5).
7. **`2a` cambia el id de 15 de las 17 proposiciones del caso y de ninguna de los vocabularios**,
   porque en un vocabulario el contexto y el espacio de nombres coinciden (§5.3).
8. **La identidad solo decide una comprobación.** Con el término por contexto como hoy y un
   puente declarado (`2c`), RDF pasa el nivel 2 igual; lo único que queda en rojo es «one
   identity», que presupone la respuesta. Si el dueño elige `2c`, lo que cambia es esa
   comprobación (§5, §6).
9. **Defecto 3, el nombre del grafo.** kimun no guarda el IRI del grafo en ninguna parte: de un
   contexto guarda su nombre, el IRI de sus términos y dónde se declaró (medido, §4). Con un
   lugar donde guardarlo y el export usándolo (`3a`) el conjunto de datos vuelve isomorfo. Usar
   para eso el `:iri` que el contexto ya tiene (`3b`) funde hoy los dos grafos en uno y cambia
   los nombres de grafo de todo export existente (5 tests) (§4, §8).
10. **Las tres juntas (`1a+2a+3a`) dejan RDF y OWL RL en `passed` en los niveles 1 y 2**, sin
    mover SKOS ni SHACL (§6).
11. **Hallazgo aparte:** `resources/kimun/vocab/schema.clj` está desfasado respecto del compilador
    de hoy; recompilarlo cambia 3 líneas (nombra `hydra/Error` en vez de un IRI crudo) porque
    `hydra` se agregó después (§9).

## 2. El hallazgo reproducido

`bin/kimun languages RDF --format text` y `bin/kimun languages "OWL RL" --format text`
(salidas completas en `salida/reproducir-rdf.txt` y `salida/reproducir-owlrl.txt`; contra rdflib
7.6.0, owlrl 7.6.2 y pyoxigraph 0.5.13):

```
RDF      1 represents   failed   [as written] 0 of 8 statements written as propositions (…); 8 left out:
                                 8 external-undeclared-predicate · [one identity] 2 of 2 things named in both
                                 graphs are a different term in each context: <http://example.org/ana> is
                                 vocab.g1/ana and vocab.g2/ana; <http://example.org/beto> is vocab.g1/beto and vocab.g2/beto
RDF      2 conserves    failed   [as written] nothing comes back: 14 statements of the dataset are missing ·
                                 [predicates declared] not isomorphic: 23 statements of the dataset are missing and 23
                                 came back that it does not have; the dataset names its graphs <http://example.org/g1>,
                                 <http://example.org/g2> and they come back as <urn:kimun:context:vocab.g1>, <urn:kimun:context:vocab.g2>
OWL RL   1 represents   failed   [as written] 10 of 12 statements written as propositions (…); 2 left out:
                                 2 external-undeclared-predicate <http://example.org/libros/escribe>
OWL RL   2 conserves    failed   [as written] not isomorphic: 2 statements of the graph are missing and 0 came back
                                 that it does not have; missing: … ana escribe libro . … berta escribe libro .
```

La batería mide cada caso dos veces: **como está escrito** y **con los predicados declarados**
(le agrega al archivo una línea `ex:knows a rdf:Property` por predicado, que es lo que el
traductor pide). La segunda lectura sirve para ver qué falla *además* del primer defecto.

| Defecto | Comprobación que lo muestra | Lo que da hoy |
|---|---|---|
| 1. Solo se escribe una afirmación si su predicado está declarado propiedad | `as written`, niveles 1 y 2 | RDF: 0 de 8 escritas. OWL RL: 10 de 12 (faltan los dos hechos de `escribe`) |
| 2. Un mismo IRI nombrado en dos grafos son dos términos | `one identity`, nivel 1 de RDF | `ex:ana` es `vocab.g1/ana` y `vocab.g2/ana` |
| 3. El nombre del grafo no vuelve | `predicates declared`, nivel 2 de RDF | `http://example.org/g1` vuelve como `urn:kimun:context:vocab.g1` |

Lo que hoy sí anda, y ninguna opción de este borrador toca: la misma afirmación en los dos grafos
son dos proposiciones y sacarla de un grafo deja la del otro (`two graphs, two propositions`), y
el contenido de cada grafo vuelve isomorfo, con literales, nodo sin nombre y lista (`graph
contents`).

## 3. Defecto 1: solo se escribe lo que tiene el predicado declarado

### 3.1 Por qué pasa

Lectura del código (rutas desde la raíz del repo):

- `components/vocabulary/src/kimun/vocabulary/compiler.cljc:176-217` (`classify-properties`):
  una relación es un IRI del espacio de nombres propio que el archivo tipa con una de las 12
  clases de propiedad (`rdf:Property`, `owl:ObjectProperty`, …; la condición está en `193-195`).
- `compiler.cljc:633`: por cada afirmación se busca su predicado entre esas relaciones y las de
  los vocabularios ya compilados. Si no está, `compiler.cljc:533-535` (`rab-loss`) la clasifica
  `:external-undeclared-predicate` y `compiler.cljc:635-640` la deja en `:lost`, con su tripleta
  de origen. No se escribe.
- El traductor no pierde en silencio: todo lo que no escribe sale en `:lost`. El defecto es que
  no lo escribe, no que lo esconda.

### 3.2 Por qué es así: es una decisión documentada

`docs/v2/drafts/decisiones-pendientes.md:81-86`, «Respuestas con los principios del dueño
(2026-12-01)», apartado **R frente a A y B**:

> - En la gramática Clojure, R es la cabeza de la forma. Esa posición es sintáctica.
> - Un término solo puede ir en esa posición si está declarado como propiedad: `relation`, o un
>   `rdf:Property` u `owl:ObjectProperty`, `DatatypeProperty` o `AnnotationProperty` compilado.
> - […]
> - El compilador de vocabularios hace esta separación desde el `rdf:type` de cada término.

Ratificada el 2026-12-12 («dale», mismo archivo, líneas 9-13). La regla quedó además en
`docs/v2/principios.md:32` («las relaciones se declaran con `relation`») y el grafo la hace
cumplir en dos lugares: `components/graph/src/kimun/graph/db.cljc:229-237` y
`components/declaration/src/kimun/declaration/core.cljc:256-263` lanzan
`:graph/undeclared-relation`. Medido (`salida/extra.txt`, sección E): una sesión que lee

| Declaración | Resultado |
|---|---|
| `(knows ana beto)` sin declarar `knows` | no se lee: `:declare/unresolved`, «Unable to resolve symbol: knows (not a relation defined with `relation` in this file, nor part of the vocabulary)» |
| `(assert-prop knows ana beto)` | no se lee: `:graph/undeclared-relation` |
| `(assert-prop #iri "http://example.org/knows" ana beto)` | no se lee: `:graph/undeclared-relation` |
| `(relation knows "conoce a")` y `(knows ana beto)` | se lee: 1 proposición |

Consecuencia: **el traductor no puede «escribir predicados no declarados»**. Lo que sí puede es
declararlos él. Eso respeta los tres primeros puntos de la decisión y cambia el último: la
separación entre propiedad y término dejaría de salir solo del `rdf:type` y saldría también del
uso.

### 3.3 Las opciones, medidas

| Opción | Qué hace | RDF como está escrito | OWL RL como está escrito |
|---|---|---|---|
| `hoy` | pierde la afirmación y la cataloga | 0 de 8; nivel 2: «nothing comes back» | 10 de 12; nivel 2 no isomorfo, faltan 2 |
| quien llama declara | el archivo de entrada trae `p a rdf:Property` (lo que hace la batería en «predicates declared») | 17 de 17, pero el archivo ya no es el que era: 23 afirmaciones en vez de 14 | 14 de 14, 22 en vez de 20 |
| `1a` | el traductor declara `(relation knows "<iri>")` por cada predicado **del espacio de nombres propio** que el archivo usa y no declara | **8 de 8**; nivel 2 isomorfo en cuanto vuelve el nombre del grafo (§4) | **12 de 12; niveles 1 y 2 `passed`** |
| `1b` | `1a`, y además un contexto nuevo por cada espacio de nombres **ajeno** que kimun no conoce, con sus relaciones | igual que `1a` (el caso no tiene predicados ajenos) | igual que `1a` |
| `R` como IRI crudo | `(assert-prop #iri "…" a b)` sin declarar nada | no se lee (tabla de §3.2); contradice la decisión | igual |

(`salida/medir.txt`, filas `hoy`, `1a` y `1b`.)

**Por qué `1a` no es inventar un hecho.** La semántica de RDF dice que todo lo que aparece como
predicado es una propiedad. Medido con la implementación de referencia (`salida/extra.txt`,
sección F): owlrl 7.6.2, perfil RDFS, sobre el grafo `g1` tal como está escrito (5 afirmaciones,
ninguna declara nada) deduce `ex:knows rdf:type rdf:Property`, y lo mismo de `address`, `age` y
`city`. El traductor declararía lo que RDF ya implica.

**Qué queda escrito con `1a`** (`salida/declaraciones/1a-rdf-escrito.clj`): las mismas
declaraciones de hoy más una línea `(relation knows "http://example.org/knows")` por predicado
usado. El texto de la relación es el IRI porque el archivo no trae `rdfs:comment`; eso ya es así
hoy para una propiedad declarada sin comentario (`compiler.cljc:146-164`).

**Qué vuelve con `1a`.** La batería exporta sin las relaciones declaradas, y vuelve isomorfo. El
export completo (`kimun export-rdf`) escribe además, por cada relación, `p rdf:type rdf:Property`
y `p rdfs:comment "<iri>"` en el grafo del contexto, y su procedencia en el grafo
`kimun.provenance`: para el caso, 14 cuádruplas en los grafos del caso y 6 de procedencia que el
archivo no trae (`salida/extra.txt`, sección C). Con `2a` esas cuádruplas caen en el grafo del
espacio de nombres y los grafos `g1` y `g2` vuelven limpios (12 en `vocab.exampleorg`, 0 en
`g1` y `g2`).

### 3.4 El costo

**En los vocabularios que kimun trae** (`salida/vocabularios.txt`: cada uno de los 22 con fuente
se recompiló desde `resources/kimun/vocab/sources/` con las funciones de `kimun vocab compile`):

| | Hoy | `1a` | `1b` |
|---|---|---|---|
| Afirmaciones en las fuentes | 33.272 | | |
| Proposiciones escritas | 32.553 | +0 | +274 |
| Relaciones declaradas nuevas | | 0 | las de 13 contextos nuevos (11 espacios de nombres distintos) |
| Líneas que cambian en los `.clj` versionados | | **0** | 9 de 22 archivos (`dcat`, `dcterms`, `earl`, `foaf`, `hydra`, `owl`, `qudt`, `time`, `vann`) |
| Perdidas por predicado sin declarar | 276: 0 propias, 1 de un vocabulario que kimun trae, 275 de fuera | 276 | 2 de esas 276 siguen sin escribirse (1 en `qudt`, 1 en `vann`) |

`1a` no toca ningún vocabulario porque en ninguno hay un predicado propio sin declarar: los 276
casos son de otros espacios de nombres (`vs:term_status` 143 veces entre `foaf` e `hydra`,
`dcam:rangeIncludes`, `vaem:*`, `cc:*`, …; la lista completa está al final de la salida). Ningún
id cambia con `1a`: el texto que sale es idéntico byte a byte al versionado en 21 de 22 (el
número 22 es `schema`, por una razón ajena, §9).

`1b` sí los cambia, y trae tres cosas que conviene mirar antes de adoptarla:

- crearía un contexto para `http://schema.org/` (con `http`), distinto del `vocab.schema` que
  kimun trae (`https://schema.org/`): `dcat` e `hydra` escriben el IRI viejo;
- crearía un contexto para una errata de la fuente de `earl` (`…/owlversionInfo`, sin `#`);
- `qudt` usa `prov:derivedFrom`, que el vocabulario `prov` no declara: es de un espacio de
  nombres que kimun sí trae, así que ni `1b` la escribe. La que queda en `vann` no miré por qué.

**En los tests** (§8): `1a` cambia 16 aserciones, todas en
`components/language-battery/test/kimun/language_battery/battery_test.cljc`; ninguna en los
otros 24 namespaces corridos.

**En lo ya publicado** (§9): nada con `1a`.

### 3.5 Recomendación

**`1a` ahora.** Cumple la letra de la decisión (toda `R` está declarada con `relation`), coincide
con lo que RDF implica, hace pasar OWL RL entero y no mueve un byte de lo que kimun trae.

`1b` no hace falta para la batería y es la que decide si kimun puede leer «un grafo cualquiera»
de verdad, porque un grafo cualquiera usa predicados de muchos espacios de nombres. Va después y
es decisión del dueño (§10, decisión 2): crear contextos por espacio de nombres ajeno es darle
al traductor permiso para declarar relaciones en nombre de un vocabulario que no es suyo.

Queda una decisión chica dentro de `1a` (§10, decisión 1): cómo se marca que la relación la
declaró el traductor y no la fuente.

## 4. Defecto 3: el nombre del grafo no vuelve

(Va antes que el defecto 2 porque no depende de ninguna decisión del dueño sobre identidad.)

### 4.1 Por qué pasa

- El export le pone nombre al grafo con el nombre del contexto y nada más:
  `components/rdf/src/kimun/rdf/turtle.cljc:254-257` (`graph-of`) llama a
  `components/rdf/src/kimun/rdf/iri.cljc:128-131` (`context-iri`), que es
  `urn:kimun:context:<nombre>`. Es la primera regla de la tabla pública del export
  (`turtle.cljc:40-43`).
- El traductor se queda con el último tramo del IRI del grafo para armar el nombre del contexto
  (`components/language-battery/src/kimun/language_battery/translate.cljc:71-75`:
  `http://example.org/g1` → `g1` → `vocab.g1`) y el IRI completo no se escribe en ninguna parte.
- Aunque se escribiera, no habría dónde guardarlo: de un contexto el grafo guarda su nombre, el
  IRI **de sus términos** y dónde se declaró (`components/graph/src/kimun/graph/db.cljc:537-548`).
  Medido (`salida/extra.txt`, sección G): `(get (:contexts db) "vocab.g1")` es
  `{:context "vocab.g1", :iri "http://example.org/", :at {…}, :how :observed, :by nil}`, y de
  los 9 contextos de esa sesión ninguno es `A` ni `B` de una proposición: hoy no se puede decir
  nada *sobre* un contexto (es el nodo D1 del plan).

El `:iri` de un contexto no es el nombre del grafo: es el prefijo con que se arman los IRIs de
sus términos (`iri.cljc:94-108`). En el caso, los dos contextos tienen el mismo
(`http://example.org/`).

### 4.2 Las opciones, medidas

Todas sobre la lectura «predicates declared», para aislar este defecto del primero.

| Opción | Qué hace | RDF nivel 2, `predicates declared` |
|---|---|---|
| `hoy` | el grafo se llama `urn:kimun:context:vocab.g1` | no isomorfo: faltan 23 y sobran 23 (todas, por el nombre) |
| `3a` | el contexto declara el IRI de su grafo y el export lo usa; el que no declara nada sigue llamándose `urn:kimun:context:…` | **isomorfo** |
| `3b` | el export usa como nombre del grafo el `:iri` que el contexto ya tiene | no isomorfo: faltan 23 y sobran 21; los dos grafos vuelven como uno solo, `<http://example.org/>` |
| `3b` con `2a` | lo mismo, cuando el contexto es solo un grafo y su `:iri` es el IRI del grafo | isomorfo |
| una proposición sobre el contexto | `(algo vocab.g1 #iri "http://example.org/g1")` | no medido: hoy un contexto no puede ser `A` (D1) |

(`salida/medir.txt`, filas `3a`, `3b`, `1a+2a+3b`.)

`3b` es tentadora porque no agrega nada, pero cambia el significado de `:iri` según el contexto
tenga o no términos propios, y le cambia el nombre de grafo a todo contexto que ya declara un
`:iri`: 32 archivos en este repo, los 24 de `resources/kimun/vocab/` y 8 de `kimun/`
(`grep -rlE '\{:iri "' kimun resources/kimun/vocab/*.clj | wc -l`, 2026-12-28). Cinco tests lo
ven (§8).

**La vuelta al revés.** El export tiene una inversa, `kimun.rdf.iri/iri->ref`, que dice a qué
vuelve un IRI. Medido (`salida/extra.txt`, sección D): hoy `urn:kimun:context:vocab.g1` vuelve a
`{:kind :context, :name "vocab.g1"}`. Con `3a`, `http://example.org/g1` vuelve a
`{:kind :term, :name "vocab.exampleorg/g1"}`: lo toma por un término, porque empieza con el
espacio de nombres. La inversa necesita la misma tabla que el export (contexto → IRI de grafo);
está en el corte (§11).

### 4.3 Costo y recomendación

`3a` no cambia ningún id (el id de una proposición sale de `R`, `A`, `B` y el **nombre** del
contexto, que no cambia) ni ningún export existente (ningún contexto declara hoy un IRI de
grafo). En los tests solo cambia el de la batería que hoy espera el nombre `urn:kimun:context:…`.

**Recomendación: `3a`**, con una clave propia en el `ns` del contexto, distinta de `:iri`
(`db.cljc:548` guardaría una clave más). Cuando el contexto sea una entidad (D1), ese dato pasa
a ser un atributo suyo al lado del `:context/iri` que ya propone
`docs/v2/drafts/diseno-grafo-publicado-crab.md:84`. No pide ninguna decisión del dueño salvo el
nombre de la clave.

## 5. Defecto 2: un mismo IRI en dos grafos son dos términos

### 5.1 Por qué pasa

- El compilador conoce un solo espacio de nombres «propio» por compilación y le da el nombre del
  contexto: `compiler.cljc:601-602` arma `vocab.<prefijo>` y lo asocia al IRI propio, y
  `compiler.cljc:488-496` (`format-node`) escribe todo IRI propio como `vocab.<prefijo>/<local>`.
  El `prefijo` hace dos trabajos: nombra **el contexto que guarda las afirmaciones** y nombra
  **el espacio de nombres de los términos**.
- En un vocabulario los dos coinciden (un archivo, un grafo, un espacio de nombres). En un
  conjunto de datos no: `translate.cljc:87-88` compila cada grafo con su prefijo (`g1`, `g2`) y
  el mismo espacio de nombres (`http://example.org/`), y `ex:ana` sale `vocab.g1/ana` en uno y
  `vocab.g2/ana` en el otro.
- Un término de kimun es su nombre. Dos nombres, dos nodos.

El mismo mecanismo duplica las relaciones: hoy `ex:knows` son dos relaciones declaradas,
`vocab.g1/knows` y `vocab.g2/knows` (`salida/extra.txt`, sección A).

**Al exportar no se nota**, y por eso el contenido de cada grafo vuelve bien: los dos contextos
tienen el mismo `:iri` y los dos nombres dan el mismo IRI. Se nota adentro, que es donde kimun
consulta, y al leer de vuelta: `iri->ref` de `http://example.org/ana` contesta siempre
`vocab.g1/ana` (`salida/extra.txt`, sección D), así que lo que `g2` dice de ana volvería
colgado del término de `g1`.

### 5.2 Qué dicen los documentos del núcleo

Aquí hay dos lecturas, y elegir entre ellas es del dueño:

- `docs/v2/00-nucleo.md` **3.1**: «Igualar cadenas no identifica símbolos». **3.2**: «Un símbolo
  nace en el contexto de su fuente; extender su alcance o declararlo equivalente a otro es
  curaduría explícita». `docs/v2/principios.md`, principio 1: «Que dos cosas sean la misma es una
  proposición declarada, nunca una coincidencia de nombres».
  `docs/v2/14-juego-del-lenguaje.md` §3: los contextos se cruzan «solo por proyecciones y
  equivalencias promovidas […], nunca por igualdad de cadenas de texto».
- RDF dice lo contrario por construcción: un IRI es una identidad global, y dos grafos que
  escriben `http://example.org/ana` hablan de lo mismo. Un IRI no es una cadena cualquiera: es
  un nombre acuñado a propósito para valer fuera de su archivo.

La pregunta para el dueño es **cuál es «el contexto de su fuente» de un IRI**: el grafo donde
aparece (y entonces `ex:ana` nace dos veces) o el espacio de nombres que lo acuña (y entonces
nace una vez, en `http://example.org/`).

Un dato que pesa: **kimun ya trata así a los vocabularios**. `foaf/Person` escrito en cualquier
contexto es el término `vocab.foaf/Person`, el mismo en todos; lo que pertenece a cada contexto
es la proposición, no el término. La opción `2a` es esa regla aplicada a `http://example.org/`.

### 5.3 Las opciones, medidas

Sobre el caso con los predicados declarados (`salida/extra.txt`, sección A; `salida/medir.txt`).

| Opción | Cómo queda escrito `ex:ana` | Nodos de `ex:ana` | «¿Qué se dice de ana?» | Relaciones de `ex:knows` | `one identity` | Ids del caso que cambian |
|---|---|---|---|---|---|---|
| `hoy` | `vocab.g1/ana`, `vocab.g2/ana` | 2 | 3 proposiciones por nodo, cada una en su grafo | 2 | falla | — |
| `2a` el término es del espacio de nombres | `vocab.exampleorg/ana` | **1** | 6 proposiciones: 3 en `vocab.g1`, 3 en `vocab.g2` | 1 | **pasa** | 15 de 17 |
| `2b` el término es su IRI | `#iri "http://example.org/ana"` | 1 | 6: 3 y 3 | 1, pero `ex:knows` como `A` o `B` es otro nodo (`#iri …/knows`) distinto de la relación | falla, por cómo cuenta la comprobación | 15 de 17 |
| `2c` como hoy, más un puente declarado | `vocab.g1/ana`, `vocab.g2/ana` y `(owl/sameAs vocab.g1/ana vocab.g2/ana)` en un contexto de puentes | 2 | 3 por nodo; el puente está, pero ninguna consulta de kimun lo sigue sola (nodo D5 del plan) | 2 | falla | 0 |

En las cuatro, la afirmación compartida sigue siendo dos proposiciones y sacarla de un grafo deja
la otra: el contexto sigue siendo parte del id de la proposición.

**Cómo queda `2a`** (`salida/declaraciones/1a+2a+3a-rdf-escrito.clj`), que es lo que conviene
mirar antes de decidir:

```clojure
(ns vocab.exampleorg                       ; el espacio de nombres: aquí nacen los términos
  "Espacio de nombres http://example.org/"
  {:iri "http://example.org/"})
(relation address "http://example.org/address")
(relation knows "http://example.org/knows")      ; … y las otras cuatro

(ns vocab.g1                               ; el grafo: solo afirmaciones
  "Vocabulary g1"
  {:iri "http://example.org/g1" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.exampleorg :as exampleorg]))
(exampleorg/knows exampleorg/ana exampleorg/beto)
(exampleorg/age exampleorg/ana #xsd/integer "42")

(ns vocab.g2 … (:require [vocab.exampleorg :as exampleorg]))
(exampleorg/knows exampleorg/ana exampleorg/beto)
(exampleorg/greeting exampleorg/ana #lang/es "hola")
```

El nombre `exampleorg` lo inventó el script a partir del IRI; el traductor de verdad lo tomaría
del `@prefix ex:` del archivo o de una opción.

**Sobre `2b`.** Es la más fiel a RDF y la menos legible, y parte en dos la identidad de un
predicado: `ex:knows` es la relación `vocab.exampleorg/knows` cuando va de cabeza y el nodo
`#iri "http://example.org/knows"` cuando se dice algo de él (`ex:knows a rdf:Property`,
`owl:inverseOf`, `rdfs:domain`). Los axiomas de OWL hablan de propiedades todo el tiempo. La
comprobación `one identity` le da rojo porque solo cuenta términos con nombre
(`translate.cljc:130` descarta los `#iri`); el nodo sí es uno.

**Sobre `2c`.** Es la lectura literal del núcleo (3.2). Deja todo como está y agrega la
equivalencia como dato. Con ella el nivel 2 pasa igual (`1a+2c+3a`: RDF 2 `passed`), y el nivel 1
queda en `failed` solo por `one identity`, que habría que cambiar por «hay un puente declarado
por cada cosa compartida». El costo no es de ids sino de uso: para contestar «todo lo de ana» hay
que seguir los puentes, y eso hoy no existe en el motor.

### 5.4 El costo de `2a`

- **Vocabularios que kimun trae: ningún id ni nombre cambia.** `2a` no toca el compilador para
  un archivo de un solo grafo: el caso de OWL RL (un grafo, un espacio de nombres) conserva sus
  14 ids y sus 17 nombres (`salida/medir.txt`, tabla de ids, filas `2a`).
- **El caso de RDF: cambian 15 de 17 ids y 11 de 15 nombres** (los 2 ids que se conservan son los
  de `rdf:first` y `rdf:rest`, que no nombran nada del caso). Nadie depende de esos ids: el caso
  se traduce en cada corrida.
- **Aparece un contexto por espacio de nombres** que el traductor crea y nadie escribió. Es el
  mismo mecanismo que `1b`; `1b+2a+3a` da los mismos resultados en la batería.
- **Tests:** solo los de la batería (§8).

### 5.5 Recomendación

**`2a`**, porque es la regla que kimun ya aplica a todo vocabulario que trae, porque es la única
con la que preguntar por `ana` dentro de kimun contesta lo que contestaría SPARQL sobre el
archivo original, y porque no le cuesta nada a lo existente. **Pero no la cierro:** contradice
la lectura literal de 3.2 del núcleo, y esa lectura es del dueño (§10, decisión 3).

## 6. Las opciones juntas

`salida/medir.txt`, tabla «resultado por nivel». Entre paréntesis, las comprobaciones que no
pasan. SKOS y SHACL dan `passed` en los niveles 1 y 2 con las 16 combinaciones corridas.

| Combinación | RDF 1 | RDF 2 | OWL RL 1 | OWL RL 2 |
|---|---|---|---|---|
| `hoy` | failed (as written, one identity) | failed (as written, predicates declared) | failed (as written) | failed (as written) |
| `1a` | failed (one identity) | failed (as written, predicates declared) | **passed** | **passed** |
| `3a` | failed (as written, one identity) | failed (as written) | failed | failed |
| `2a` | failed (as written) | failed (as written, predicates declared) | failed | failed |
| `1a+3a` | failed (one identity) | **passed** | passed | passed |
| `1a+2a` | **passed** | failed (as written, predicates declared) | passed | passed |
| `1a+2a+3a` | **passed** | **passed** | **passed** | **passed** |
| `1a+2b+3a` | failed (one identity) | passed | passed | passed |
| `1a+2c+3a` | failed (one identity) | passed | passed | passed |
| `1a+2a+3b` | passed | passed | passed | passed |
| `1b+2a+3a` | passed | passed | passed | passed |

Cada defecto se arregla con su opción y ninguna arregla el de otra: `1a` es condición de todo lo
demás en la lectura «as written», `3a` es lo único que hace pasar el nivel 2 de RDF, y la
identidad (`2a`, `2b`, `2c`) solo mueve `one identity`.

## 7. De dónde cuelga un contexto (decisión del dueño, no se cierra)

Ninguno de los tres defectos necesita una jerarquía de contextos para arreglarse. Lo que este
trabajo deja a la vista para esa decisión (nodo D4 del plan;
`docs/v2/drafts/diseno-grafo-publicado-crab.md`, D4: «hoy los contextos son planos y solo el
nombre con puntos sugiere una»):

- El traductor llama `vocab.<algo>` a todo lo que escribe (`compiler.cljc:601`): los grafos de un
  conjunto de datos quedan con el mismo apellido que FOAF o PROV, sin serlo. `vocab.g1` no es un
  vocabulario.
- Con `2a` aparecen dos clases de contexto que hoy se llaman igual: el **espacio de nombres**
  (tiene términos y relaciones, no afirma nada del mundo) y el **grafo** (solo afirma). Con `1b`,
  además, espacios de nombres que kimun declaró por su cuenta.
- Hoy de un contexto no se puede decir nada (medido, §4.1), así que no hay dónde escribir «`g1` y
  `g2` vienen del mismo archivo».

Opciones, ninguna medida más allá de lo anterior:

| Opción | Qué significa |
|---|---|
| (a) dejarlo plano | todo sigue `vocab.<x>`; se decide con D4 |
| (b) una familia de nombres por clase | por ejemplo `vocab.<p>` para espacios de nombres y `<conjunto>.<grafo>` para grafos, y la jerarquía sale del nombre con puntos, como ya pasa con los términos |
| (c) la jerarquía como dato | `(parte-de vocab.g1 <conjunto>)`; pide D1 (el contexto como entidad) |

Recomendación: **(a) para L2a**, y que el corte de `2a` deje el nombre del contexto de un grafo
como parámetro del traductor, no cableado, para que D4 lo pueda cambiar sin reescribirlo.

## 8. Los tests que cambian de resultado

`tests-con-variante.clj` redefine en el proceso las mismas funciones que `medir.clj` y corre los
tests. Selección: 25 namespaces que tocan el compilador de vocabularios, el export, la batería,
SPARQL, SHACL y el razonador (`tests-ns.txt`), en Babashka; y de nuevo en la JVM los que
Babashka no puede correr enteros (`salida/tests.txt`, su resumen en `salida/tests-resumen.txt`,
y `salida/tests-jvm.txt`).

| Variante | Aserciones que cambian (Babashka, 25 namespaces, 111 tests) | Dónde |
|---|---|---|
| `1a` | 16 | `battery_test.cljc`: `rdf-goes-to-propositions-and-back` (3), `owl-rl-axioms-go-to-propositions-and-back` (7), `skos-goes-to-propositions-and-back` (3), `shacl-shapes-go-to-propositions-and-back` (3) |
| `1a+2a+3a` | 22 | `battery_test.cljc`: las 16 anteriores, 5 más de `rdf-goes-…` y 1 de `the-table-is-ten-languages-by-three-levels` |
| `3b` | 6 | `battery_test.cljc` (1), `process_test.cljc` `isomorphic-round-trip-of-the-compiler` (1), `turtle_test.cljc` `golden-bytes-of-the-fixture-session` (2) y `text-layout` (1), `bases/cli/test/kimun/cli/sdk/rdf_test.cljc` `export-rdf-is-read-only-and-deterministic` (1) |

En Babashka la corrida `hoy` ya trae 13 fallas y 7 errores que son del entorno y no de las
variantes (ahí no hay Datalog ni base, `:database/needs-jvm`, y un namespace no cargó, §12); son
los mismos en las cuatro corridas y la tabla cuenta solo lo que se agrega. En la JVM, sobre 5
namespaces (58 tests, la batería entera incluida), `hoy` da 0 fallas, `1a` 16, `1a+2a+3a` 22 y
`3b` 4, en las mismas aserciones.

De las 16 de `1a`, diez son las que este trabajo busca cambiar (los tests de RDF y de OWL RL
afirman hoy que el nivel falla, y dejaría de fallar). **Las otras seis son un costo real:** los
tests de SKOS y de SHACL tienen cada uno un control negativo que agrega al caso una afirmación con
un predicado propio que nadie declara (`animals/barks`, `gente/nota`) y espera que quede fuera y
que la fila falle. Con `1a` esa afirmación se escribe y la fila pasa. El control sigue haciendo
falta (prueba que la batería ve una pérdida) y hay que rehacerlo con algo que el traductor siga
sin poder escribir: un sujeto literal, un nodo sin nombre en ciclo, o un predicado ajeno mientras
`1b` no exista.

Ningún test fuera de la batería cambia con `1a`, `2a` ni `3a`: ni `compiler_test`, ni el `vocab
check` de los vocabularios, ni el export dorado, ni SPARQL, SHACL o el razonador.

## 9. Lo ya publicado

- **Los paquetes de vocabulario** (`resources/kimun/vocab/packages/<p>/pkg.edn`) llevan el
  `:sha256` del `.clj` compilado. Con `1a`, `2a` y `3a` ningún `.clj` cambia, así que ningún
  paquete cambia. Con `1b`, recompilar cambiaría 9 paquetes y agregaría los de 11 espacios de
  nombres.
- **Los ids de las proposiciones** salen de `R`, `A`, `B` y el nombre del contexto. `1a` agrega
  proposiciones y no cambia ninguna existente; `3a` no toca ids; `2a` cambia ids solo en lo que
  se traduzca *de nuevo* desde un conjunto de datos con varios grafos, cosa que hoy solo hace la
  batería.
- **Los exports ya entregados** (TriG con grafos `urn:kimun:context:…`): `3a` no los cambia;
  `3b` sí.
- **Un vocabulario que un proyecto ya compiló con `kimun vocab compile`** y que use un predicado
  propio sin declararlo ganaría, al recompilarse con `1a`, una relación y las proposiciones que
  hoy pierde. No pierde ni renombra nada. Cuántos hay fuera de este repo no lo medí.
- **`schema.clj` está desfasado, con o sin este trabajo.** Recompilado hoy cambia 3 líneas y gana
  un `:require` de `vocab.hydra` (`schema-desfasado.clj`, `salida/schema-desfasado.txt`): el
  vocabulario `hydra` entró después y `schema` no se recompiló. `kimun vocab check` no lo nota
  porque el resultado es isomorfo. Es higiene aparte; lo anoto porque cualquier corte que
  recompile los vocabularios lo va a arrastrar.

## 10. Recomendación y decisiones para JP

**Recomendación: `1a` + `3a` ahora, y `2a` cuando el dueño confirme la identidad.** `1a` y `3a`
no dependen de ninguna decisión abierta, dejan OWL RL en `passed` en los dos niveles y RDF en
`passed` en el nivel 2; del nivel 1 de RDF queda una sola comprobación, la de identidad.

Lo que es del dueño:

1. **Cómo se marca una relación que declaró el traductor** (dentro de `1a`). (a) Nada: es una
   `relation` más. (b) Con autor y modo propios (`:how :calculated`, `:by "kimun vocab compile"`),
   para que se distinga de lo que la fuente dijo (principio 6: «todo lo dicho es dicho por
   alguien»). Recomiendo (b). No medí qué muestra cada una en el export.
2. **Predicados de espacios de nombres ajenos (`1b`).** (a) Se siguen perdiendo, catalogados,
   como hoy (276 en lo que kimun trae). (b) El traductor crea un contexto por espacio de nombres
   y declara ahí la relación: +274 proposiciones y 13 contextos en lo que kimun trae, incluidos
   un `schema.org` con `http` y una errata. (c) Lo mismo, pero solo cuando quien traduce lo pide
   (una opción del comando), y los vocabularios que kimun trae no se recompilan. Recomiendo (c).
3. **Si un mismo IRI en dos grafos es el mismo término** (§5). (a) Sí, y el término es del
   espacio de nombres (`2a`): un nodo, 15 ids del caso cambian, nada de lo existente. (b) Sí, y
   el término es el IRI crudo (`2b`): un nodo, ilegible, y parte la identidad de los predicados.
   (c) No: dos términos y un puente declarado (`2c`): nada cambia de id, y «todo lo de ana» pide
   seguir puentes, que el motor no hace (D5). Recomiendo (a). Si es (c), la comprobación `one
   identity` de la batería se cambia por la del puente.
4. **De dónde cuelga un contexto y cómo se llama el de un grafo** (§7). (a) Plano y `vocab.<x>`
   por ahora; (b) familias de nombres; (c) jerarquía como dato, con D1. Recomiendo (a) y decidirlo
   en D4.
5. **El nombre de la clave del IRI del grafo** (dentro de `3a`): `:graph` u otro. Es de nombre,
   no de fondo.
6. **Dónde vive el traductor de conjuntos de datos.** Hoy repartir un archivo de varios grafos en
   contextos lo hace la batería (`translate.cljc`), no el producto: `kimun vocab compile` recibe
   un archivo y escribe un contexto. (a) Se queda en la batería, y kimun «lee RDF» solo en la
   prueba. (b) Pasa al producto (`kimun.vocabulary`) y la batería lo llama. Recomiendo (b): si no,
   la batería mide un traductor que nadie más puede usar.

## 11. El orden de cortes

Cada corte es una tarea con sus tests; ninguno depende de una decisión que no esté nombrada.

1. **`1a`: el compilador declara la relación de un predicado propio usado.** Cambia
   `compiler.cljc:176-217`. Tests: un caso nuevo en `compiler_test.cljc`; en `battery_test.cljc`,
   las 10 aserciones de RDF y OWL RL pasan a esperar lo nuevo y los dos controles negativos de
   SKOS y SHACL se rehacen. Resultado esperado en `kimun languages`: OWL RL `passed` en 1 y 2.
   Espera: decisión 1 (se puede hacer con (a) y cambiar después sin mover ids).
2. **`3a`: el contexto guarda el IRI de su grafo y el export lo usa.** Cambia `db.cljc:537-548`
   (una clave más), `turtle.cljc:254-257`, la regla de `turtle.cljc:40-43` y su inversa
   `iri.cljc:189-221`; el traductor escribe la clave. Resultado esperado: RDF `passed` en 2.
   Espera: decisión 5.
3. **El traductor de conjuntos de datos pasa al producto** (decisión 6), con el nombre del
   contexto de cada grafo como parámetro (decisión 4).
4. **`2a`: un contexto por espacio de nombres**, o el cambio de la comprobación si el dueño elige
   `2c`. Resultado esperado: RDF `passed` en 1. Espera: decisión 3.
5. **`1b`, si se decide** (decisión 2). Con (c) no toca los vocabularios que kimun trae.
6. **Higiene, independiente:** recompilar `schema` (§9).

Los cortes 1 y 2 son independientes entre sí y se pueden hacer en cualquier orden.

## 12. Lo que no medí

- **Ninguna opción corrió con el producto cambiado.** Las variantes sustituyen una función dentro
  del proceso del script (`comun.clj`). Un test que lanza otro proceso (`bin/kimun`) no ve la
  sustitución: su resultado aquí no cambia aunque cambiaría con el producto cambiado.
- **La suite completa.** Corrí 25 namespaces elegidos por lo que tocan (`tests-ns.txt`), no los
  de todo el repo. Un test de otro namespace que dependa del export o del compilador por un
  camino que no vi no está contado.
- **`kimun.notation.spec-export-test` no cargó en Babashka**: «resources/kimun/vocab/dc.clj:1:
  the file took more than 10000 ms to evaluate (an endless loop?); the evaluation was abandoned»
  (`salida/tests.txt`, primera línea). En la JVM sí cargó, y sus 20 tests pasan igual con las
  cuatro variantes (`salida/tests-jvm.txt`).
- **Un grafo RDF «cualquiera» de verdad.** Medí los dos casos de la batería y las fuentes de los
  22 vocabularios. No medí un conjunto de datos grande ni uno con muchos espacios de nombres por
  grafo, ni cuántos contextos crearía `1b` o `2a` ahí.
- **Nodos sin nombre compartidos entre grafos.** En TriG una etiqueta `_:x` vale para todo el
  archivo; el caso usa `_:home` en un solo grafo. kimun nombra un nodo sin nombre por su
  contenido (`compiler.cljc:346-444`), sin contexto: no medí si dos grafos que comparten uno
  vuelven compartiéndolo.
- **Un término cuyo IRI empieza con el IRI del grafo.** En `2a` el script le da al contexto del
  grafo, como `:iri`, el IRI del grafo; un IRI como `http://example.org/g1x` saldría como término
  de ese contexto. El corte no debería darle espacio de nombres a un contexto que es solo un
  grafo; hoy `db.cljc:545-547` exige un `:iri` a todo contexto que declare metadatos.
- **Cómo elegir el prefijo de un espacio de nombres** (`exampleorg` es invento del script) y qué
  pasa cuando dos archivos traen el mismo espacio de nombres con relaciones distintas.
- **El export completo con `1a` marcado como calculado** (decisión 1, opción b): medí el export
  con la relación declarada a secas.
- **`2c` en uso:** medí que el puente queda escrito y que la batería da lo mismo, no una consulta
  que lo siga.
- **La jerarquía de contextos** (§7): no medí ninguna de sus opciones; solo qué guarda kimun hoy
  de un contexto.
- **Proyectos fuera de este repo** que ya compilaron vocabularios propios: no sé cuántos ganarían
  relaciones con `1a`.
- **La lectura de vuelta de un TriG exportado** hacia proposiciones (importar lo que kimun
  exportó): medí `iri->ref` sobre tres IRIs, no un import entero; kimun no tiene ese comando.
- **El perfil de RDF que deduce `rdf:Property`** lo comprobé con owlrl, no contra el texto de la
  recomendación del W3C.

## 13. Cómo reproducir

Todo en `runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta/` (2026-12-28, commit
`1e55ebe0`). `correr.sh` pone el candado, el tope de memoria y el entorno de
`docs/operacion-agentes.md` (`KIMUN_POD` y `KIMUN_SEMANTIC_PYTHON` apuntando al checkout
principal):

```bash
R=runs/research/2026-12-28-crab-datomic/rdf-ida-y-vuelta
bin/kimun languages RDF --format text ; bin/kimun languages "OWL RL" --format text     # §2
$R/correr.sh medir.clj --volcar $PWD/$R/salida/declaraciones   # §3 a §6; de lo volcado se versiona una parte
$R/correr.sh extra.clj                                                                   # §3.2, §3.3, §4, §5
$R/correr.sh vocabularios.clj                                                            # §3.4
$R/correr.sh schema-desfasado.clj                                                        # §9
TOPE_S=2400 MEM_GB=4 $R/correr.sh tests-con-variante.clj hoy,1a,1a+2a+3a,3b $(cat $R/tests-ns.txt)   # §8
timeout 2700 flock /tmp/kimun-bb.lock ~/bin/memcap 5 clojure -J-Xmx1500m -M:dev:test \
  $R/tests-con-variante.clj hoy,1a,1a+2a+3a,3b kimun.language-battery.battery-test \
  kimun.session.session-test kimun.notation.spec-export-test kimun.rdf.turtle-test \
  kimun.vocabulary.compiler-test                                                         # §8, JVM
```

| Archivo | Qué es |
|---|---|
| `comun.clj` | las variantes: qué función del producto sustituye cada una y con qué |
| `medir.clj`, `salida/medir.txt` | la batería (RDF, OWL RL, SKOS, SHACL) con 16 combinaciones, cada comprobación, y los ids y nombres frente a hoy |
| `salida/declaraciones/` | las declaraciones que escribe el traductor con `hoy`, `1a`, `1a+2a+3a`, `1a+2b+3a`, `1a+2c+3a` y `1b+2a+3a` |
| `extra.clj`, `salida/extra.txt` | nodos por cosa compartida, el export completo, la inversa del export, la cabeza sin declarar, lo que deduce owlrl y qué guarda kimun de un contexto |
| `vocabularios.clj`, `salida/vocabularios.txt` | los 22 vocabularios recompilados con `hoy`, `1a` y `1b`, y la lista de predicados sin declarar |
| `schema-desfasado.clj`, `salida/schema-desfasado.txt` | la diferencia de `schema.clj` con su recompilación |
| `tests-con-variante.clj`, `tests-ns.txt`, `salida/tests.txt`, `salida/tests-resumen.txt`, `salida/tests-jvm.txt` | los tests con cada variante |
| `salida/reproducir-rdf.txt`, `salida/reproducir-owlrl.txt` | el hallazgo con `kimun languages` |
