---
estado: borrador
posee: diseño y medidas de las fases A a D del plan del grafo contextual (nodo A0)
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, runs/research/2026-12-28-crab-datomic/, kimun-spec-grafo-contextual.md, docs/v2/drafts/diseno-database-datomic.md]
al: 2026-12-28
---

# La base publicada pasa a ser el grafo: lectura, tiempo, especulación y esquema CRAB

> Borrador de diseño (2026-12-28, `task-disenar-y-medir-como-la-base-publicada-pasa-a-ser-el-grafo-lectura-tiempo-especulacion-y-esquema-cra`).
> No es autoridad y no cambia código. Cubre las fases A a D del plan
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`). Fuera: la capa G y la batería
> de lenguajes formales (fases E, L y W). Las medidas son sobre las proposiciones reales de este repo
> (commit `cc5af846`), en una copia temporal, con `com.datomic/local` 1.0.301 (`versions.edn`).
> **Medido** quiere decir que hay un comando y una salida en `runs/research/2026-12-28-crab-datomic/`;
> lo demás es lectura del código o inferencia, y se dice.

## 1. Lo que dicen las medidas

1. **La base en disco ya responde lo mismo que la vista `:mem`.** Las ocho consultas de la prueba
   dan las mismas filas contra la base que `graph-store` escribe hoy y contra el esquema propuesto,
   en los mismos milisegundos (15–170 ms contra 12–70 ms de la vista). Lo que se ahorra es construir
   la vista: la primera consulta de `graph-query` tarda 4,3 s. (Medido, §8.2 y §8.3.)
2. **Las consultas no pasan tal cual.** El texto que hoy acepta `d-q` falla contra Datomic en al menos
   una forma (`not` con variable libre: `:db.error/insufficient-binding`), y Datomic no reordena
   cláusulas: la misma regla recursiva tarda 7,7 s o 0,28 s según el orden, y un `not-join` mal
   ordenado agotó `-Xmx2g`. La traducción de `graph-query` no se borra en A1: cambia de trabajo.
   (Medido, §8.3 y §8.6.)
3. **Hoy una publicación mediana no es atómica.** Quitar un archivo de 1116 proposiciones se escribió
   en 6 transacciones; las tres publicaciones de la prueba, en 36. Con `:db/retractEntity` la misma
   baja son 2232 ops y 21.216 datoms: cabe en una. El tope medido es entre 80.000 y 120.000 datoms
   por transacción (`Tx too large`). Solo la primera carga (329.393 datoms) no cabe. (Medido, §8.2,
   §8.4 y §8.8.)
4. **Hoy una proposición quitada deja una entidad a medias**: las 1116 quedaron con `:prop/id`,
   `:entity/id` y `:entity/kind`. Con `retractEntity` no queda ninguna; quedan 490 nodos que ya
   nadie nombra y, si hay RAB aparte, 1116 RAB sin CRAB. (Medido, §8.2 y §8.4.)
5. **La cabeza esperada dentro de la transacción funciona de tres maneras**: `:db/cas`
   (`:db.error/cas-failed`, no queda nada escrito), una función de transacción en el classpath
   (con `datomic/ion-config.edn`) y un lote único en la transacción (`:db.error/unique-conflict` al
   reenviarlo). (Medido, §8.4.)
6. **«Qué cambió» sale de `history` en 25–50 ms**, con su causa en la misma consulta, si la
   publicación es una transacción que dice su lote. `since` solo da altas. (Medido, §8.5.)
7. **`d/with` cuesta lo mismo que publicar**: 1,3 s el valor hipotético de la baja de 1116
   proposiciones, 1,3 s la transacción real. Validar un alta chica son 1 ms más la consulta.
   (Medido, §8.4.)
8. **`:db/noHistory` no hace nada en Datomic Local**: 30 reescrituras de 2000 valores dejan 118.000
   datoms en `history` con y sin la marca, también después de cerrar y abrir, y el mismo tamaño en
   disco. Lo calculado que cambia seguido va en otra base o no se guarda. (Medido, §8.8.)
9. **Las refs nativas y las entidades de CRAB no encarecen la base**: 329.884 datoms y 13 MB con
   relación, contexto, RAB, fuente, revisión y ocurrencia como entidades, contra 286.901 datoms y
   20 MB de la base de hoy (que lleva `:prop/extra-edn` en 8029 de 12.254 proposiciones y 578
   trozos de blob). Un proceso que solo lee la base ya indexada ocupa 289–307 MB de RSS. (Medido,
   §8.2, §8.3 y §8.7.)
10. **En este repo RAB y CRAB casi coinciden** (12.251 RAB para 12.254 CRAB) y ninguna proposición
    trae `:why`, `:fingerprint`, `:also-at` ni `:rev`: D3 y D6 se deciden por el modelo, no por lo
    que este repo ahorra. (Medido, §8.1.)

## 2. Correcciones a `uso-actual-de-datomic.md`

Comprobé en el código (`cc5af846`) cada punto en que este borrador se apoya. Las rutas y líneas de
Bases, Esquema, Tiempo y Especulación están bien. Lo que hay que corregir o precisar:

| Dice | Es |
|---|---|
| `with-ops` «solo lo usa un test» | Además no está en `kimun.database.interface`: el test lo llama por `core`. Tampoco está `pull`. La interface expone `open`, `close!`, `db` (con as-of), `q`, `entities`, `transact!`, `publish!`, `complete?`, `exists?` y `stand-in`. El borrador `diseno-database-datomic.md` lista `with-ops` y `pull` en la interface: no llegaron. |
| En `:prop/extra-edn` van `:why`, `:fingerprint`, `:source(s)`, `:rev` | Va la diferencia entre la proposición y lo que sus atributos reconstruyen (`stored.cljc:38-50`). En este repo eso es `:source` en 6899 proposiciones, `:a` en 1457 y `:b` en 1772; `:why`, `:fingerprint` y `:rev` no aparecen en ninguna (medido, §8.1 y §8.2). `:a` y `:b` caen ahí cuando el nodo no se reconstruye de sus atributos: términos con `:iri`, números, booleanos y vectores (inferido de `stored.cljc:63-103`). |
| Una proposición quitada deja su entidad «con `:prop/id` y sin `:prop/r`» | Le quedan `:prop/id`, `:entity/id` y `:entity/kind :proposition` (`stored.cljc:214`; medido). |
| `pull` «lee el mapa de la vista» | Lee `data`, el mapa `{id {attr #{valor}}}` que la vista arma desde `db->datoms` (`graph_query/core.cljc:226-232`): no pasa por Datomic. |
| En `:blob/*` van «…hooks, la huella y las actividades» | Va toda clave del `db` que no sea `:propositions` ni `:prop-index`, más huella, archivos y actividades (`graph_store/core.cljc:26-46`, `stored.cljc:248-258`). En este repo: `:commands :contexts :plugins :projections :relations :store-links :store-namespace :type-bindings :types :views`; 578 trozos, 195.456 caracteres. |
| «más de 4000 ítems se parten en varias transacciones» | Los ítems son ops, no proposiciones: quitar una proposición son unas diez ops, así que el corte llega con unas 400 proposiciones (medido: 6 transacciones para 1116). |
| «Un anchoring es archivo + línea» | En lo `:observed`, ese archivo es la declaración que lee (30 archivos distintos en este repo), no la fuente leída; la fuente va en `:source {:path}` (575 rutas distintas) y en `:prop/source-file` (medido, §8.1). |

No comprobé, porque este borrador no se apoya en ellos: las líneas de `anchoring/declared.cljc`,
`support/support.cljc` y `adapters/semantic/kimun_semantic/ops.py`.

## 3. El esquema que queda

Probado entero en la prueba (`medir.clj`, `crab-schema`). `ref` es referencia nativa.

| Entidad | Atributos | Nodo |
|---|---|---|
| Nodo | `:entity/id` (identidad), `:entity/kind`, `:term/name`, `:anchor/path`, `:anchor/locator-edn`, `:files/pattern`, `:generated/path`, `:literal/lexical`, `/datatype`, `/lang` | como hoy |
| Relación | la entidad del término `term:<nombre>` más `:rel/name` (identidad), `:rel/doc`, `:rel/kind`, `:rel/context` (ref) | D1 |
| Contexto | la entidad del término más `:context/name` (identidad), `:context/iri`, `:context/parent` (ref) | D1, D4 |
| Regla de transporte | `:transport/id`, `:transport/from`, `:transport/to`, `:transport/relation` (refs) | D4 |
| CRAB | `:prop/id` (identidad), `:prop/r`, `:prop/a`, `:prop/b`, `:prop/context` (refs), `:prop/seq`, `:proposition/how`, `:proposition/by`, `:prop/source` (ref) | A1, D1 |
| RAB | `:rab/id` (identidad), `:rab/r`, `:rab/a`, `:rab/b` (refs), y `:prop/rab` en el CRAB | D3, si JP lo decide |
| Anchoring | `:anchoring/id` (identidad), `:anchoring/prop` (ref), `:anchoring/file`, `/line`, `/how`, `/by`, `/reason`, `/replaces`, `:anchoring/occurrence` (ref) | como hoy + D7 |
| Fuente, revisión, ocurrencia | `:source/path`; `:revision/id`, `:revision/source`, `:revision/root`; `:occurrence/id`, `:occurrence/revision`, `:occurrence/line` | D7 |
| Cabeza | `:head/key` (identidad), `:head/t`, `:head/batch` | A3 |
| Publicación (en la transacción) | `:pub/batch` (único), `:pub/head`, `:pub/files-root`, `:pub/rules`, `:pub/by`, `:pub/why`, `:pub/activity` | B1 |

Elecciones mías, marcadas:

- **La relación y el contexto son la misma entidad que su término.** Así `[?p :prop/r ?re]` y
  `[?q :prop/a ?re]` unen sin pasar por el nombre. En este repo 82 de las 123 relaciones en uso son
  además sujeto de alguna proposición (su `rdfs:domain`, su `rdfs:range`); ningún contexto lo es
  todavía (medido, §8.6).
- **La forma plana se conserva aunque haya RAB.** `:prop/r`, `/a` y `/b` siguen en el CRAB; con el
  RAB como único camino, contar por relación sube de 34–52 ms a 129–140 ms (medido, §8.3).
- **La firma no lleva atributos propios**: ya está escrita como proposiciones `rdfs:domain` (237) y
  `rdfs:range` (266). D2 es una consulta sobre ellas, no esquema nuevo.
- **Sin `active?`** (como ya decidió `diseno-database-datomic.md`): vigente es estar en el valor.

Se van: `:prop/extra-edn`, `:anchoring/extra-edn`, `:prop/source-file` (pasa a `:prop/source`), y de
`:blob/*` las relaciones y los contextos. Lo que hoy cae en `extra-edn` necesita atributo: el
`:iri` de un término y el tipo de un literal que no es string (D6).

## 4. Nodo por nodo

Cada nodo: qué cambia · qué se borra · de qué depende · cómo se valida · qué decide JP.

### A. La base publicada es el grafo

**A1. `d-q` y `pull` leen la base publicada.**
Cambia: `graph-query` deja de abrir una base `:mem` por vista y consulta el valor de la base del
proyecto; `translate` emite refs nativas en vez de unir por `:kimun.graph-query/eid`, y sigue
haciendo lo que Datomic no hace (formas de `:find`, `not` con variable libre, orden de cláusulas en
reglas). `database` exporta `pull`. La base tiene que estar escrita antes de contestar: hoy se
escribe después de responder (`graph_store/core.cljc:162-171`), así que una consulta espera a su
escritor o lee el valor anterior a sabiendas.
Se borra: `sync!`, `collect`, `ops`, `with-appended` y el esquema de la vista
(`graph_query/core.cljc:15-174`); `:kimun.graph-query/eid`.
Depende de: A0. Necesita antes D1 mínimo (relación y contexto como refs), o se hace dos veces.
Valida: `parity_test.cljc` contra la base en disco; las consultas de `consultas.edn` con las mismas
filas; la primera consulta de una sesión abierta baja de 2,3 s (`diseno-database-datomic.md`).
Decide JP: una consulta justo después de escribir, ¿espera al escritor o lee lo publicado? (§6, 1).
No resuelto: `subclass*` hoy llama a `kimun.graph.hierarchy` sobre el mapa; pasa a regla del motor
en E2, fuera de este borrador. Hasta entonces la jerarquía sigue necesitando el mapa.

**A2. Los lectores del mapa pasan a consultar.**
Cambia: un lector por tarea. `rg -c ':propositions' components/*/src bases/*/src` da 47 archivos y
217 apariciones (2026-12-28); por brick, los mayores: `declaration-files` 28, `action` 23, `graph`
22, `project-writer` 13, `ontology-bridge` 11, `shacl` 8.
Se borra: al final, `:propositions` y `:prop-index` de `graph.db`.
Depende de: A1. Valida: los tests del brick tocado y el conteo de `rg` bajando.
Decide JP: nada. Orden que propongo: primero los que solo leen (`doctor`, `views`, `search`,
`detector`, `doc-generator`), al final los que validan antes de escribir (`action`,
`project-writer`, `declaration-files`), que dependen de C1.

**A3. La cabeza esperada dentro de la transacción; una publicación se ve entera o no se ve.**
Cambia: `publish!` escribe una sola transacción con `[:db/cas [:head/key rama] :head/t esperada nueva]`
y el lote en la transacción. Las bajas van con `:db/retractEntity` (una op por entidad en vez de
diez). La primera carga, que no cabe (329.393 datoms contra un tope de unos 10^5), se escribe por
fases y solo la última transacción mueve la cabeza; un lector que quiera lo publicado lee
`as-of (:head/t)` (medido: mismo tiempo que leer el valor actual, §8.5).
Se borra: `max-tx-items`, `phase`, el marcador `publishing`/`complete?` y el `locking` como única
defensa (`database/core.cljc:26-28,319-326,383-404`).
Depende de: A0. Valida: dos publicaciones sobre la misma cabeza, la segunda da `:database/conflict`
y no deja datoms; el mismo lote dos veces devuelve la publicación aceptada; matar el proceso a
mitad de la primera carga y reabrir muestra la cabeza anterior.
Decide JP: `:db/cas` o función de transacción (§6, 2).

**A4. Una proposición quitada no deja una entidad a medias.**
Cambia: `prop-ops` emite `[:db/retractEntity [:prop/id id]]` (`stored.cljc:209-216`).
`retractEntity` también retracta las refs que apuntan a la entidad: una proposición que nombra a
otra como A o B pierde esa ref, y hay que quitarla o rechazar la baja (C1 lo ve en el valor
hipotético).
Se borra: `gone` para proposiciones.
Depende de: A1 (el lector ya no reconstruye por `:prop/seq` de entidades sueltas). Sale junto con A3.
Valida: tras quitar un archivo, `[:find (count ?p) :where [?p :prop/id] (not [?p :prop/r])]` da 0
(hoy 1116).
Decide JP: los nodos que ya nadie nombra (490 tras la baja) y los RAB sin CRAB (1116), ¿se quedan o
se limpian? (§6, 3).

**A5. Las seis operaciones son la superficie del núcleo.**
Cambia: `kimun.database.interface` exporta `q`, `pull`, `with-ops`, `publish!`, `db` (as-of) e
`history`; hoy faltan `pull`, `with-ops` e `history`. `transact!` deja de ser pública cuando ya no
hay vistas `:mem` que la usen (`graph_query/core.cljc:165` es su único llamador).
Se borra: `entities` (leer la base entera al abrir) cuando A2 termina.
Depende de: A1. Valida: `bb arch` con la regla de que solo `database` nombra `datomic.client.api`.
Decide JP: nada.

### B. El tiempo se consulta

**B1. La transacción dice quién, por qué y con qué lote.**
Cambia: `:pub/batch`, `:pub/by`, `:pub/why` y `:pub/activity` en la transacción, además de
`:pub/head`, `:pub/files-root` y `:pub/rules`, que hoy nadie lee. `graph-store` ya recibe la
actividad en el delta (`graph_store/core.cljc:35-38`): es pasarla.
Se borra: las actividades como blob, cuando D6 las haga entidades.
Depende de: A0; conviene después de A3 (una transacción por publicación).
Valida: `[:find ?b ?why :where [?tx :pub/by "x"] [?tx :pub/batch ?b] [?tx :pub/why ?why]]` (medido: 0,3–1 ms).
Decide JP: qué vocabulario PROV se escribe (§6, 4).

**B2. «Qué cambió» entre dos publicaciones.**
Cambia: una función nueva sobre `history`: altas y bajas de `:prop/id` y de anchorings entre dos
lotes, con `:pub/why` y `:pub/by`. Con una transacción por publicación es una consulta por lote; con
varias, por rango de transacción (medido: las dos dan las 1116 bajas, 27–38 ms).
Se borra: nada. Depende de: B1 y A3.
Valida: contra la diferencia de conjuntos entre dos `as-of` (medido: iguales; la diferencia de
conjuntos tarda 117 ms).
Decide JP: nada.

**B3. «Como estaba en la publicación t» desde la CLI y el SDK.**
Cambia: `d-q` y `d-pull` aceptan una publicación (lote o cabeza); `database/db conn t` ya existe.
Depende de: A1. Valida: la consulta as-of da lo que daba entonces (medido: 39–44 ms, igual que ahora).
Decide JP: cómo se nombra una publicación para el usuario: lote, commit de `:pub/head` o fecha (§6, 5).

**B4. La historia no se pierde cuando la base se rehace.** Es decisión (§6, 6). Hoy una base que no
abre se aparta y se rehace (`database/core.cljc:164-189`): la historia de esa base queda en el
directorio apartado y la nueva empieza de cero. Mientras la base sea derivada, B2, B3 y B6 valen
solo desde la última reconstrucción.

**B5. Lo calculado y lo efímero no acumulan historia.**
`:db/noHistory` no sirve en Datomic Local (medido, §8.8). Quedan dos caminos: una base aparte por
proyecto para lo calculado, que se puede botar, o no guardar lo calculado y recalcularlo. En este
repo lo `:calculated` son 27 proposiciones: hoy no pesa. El problema real llega con embeddings y
con los veredictos de la capa G.
Depende de: A0. Decide JP: base aparte o no guardar (§6, 7).

**B6. La historia de la valoración de un hecho.** Depende de B2 y de G2. Lo que este borrador deja
listo: la consulta sobre `history` de un atributo de una entidad con su transacción y su causa
(la misma forma de B2). No se puede diseñar más sin el spec de la capa G.

### C. Especulación

**C1. Un cambio se valida sobre el valor hipotético y recién entonces se publica.**
Cambia: `guarded` y los hooks `:before-write` reciben una función de consulta sobre
`(with-ops db ops)`; si pasan, `publish!` con la cabeza que tenía ese valor. Cuesta una segunda
pasada: el `with` de la baja de 1116 proposiciones tarda 1,3 s y publicarla otros 1,3 s; un alta
suelta, 1 ms más su consulta (33 ms). Una consulta puede acotarse a lo que la transacción
hipotética tocó (`[?p :prop/id ?id ?tx]`), y un `with` encadena sobre otro (0,6 ms).
Se borra: la validación sobre copias del mapa en `project-writer/guarded.cljc`.
Depende de: A1 (los hooks ya consultan la base) y A3 (la cabeza esperada cierra la carrera entre
validar y publicar).
Valida: un cambio que un hook rechaza no mueve `t`; uno que pasa se publica con la cabeza del valor
validado; si otro publicó entremedio, `:database/conflict` y se valida de nuevo.
Decide JP: nada.

**C2. `what-if` usa `with`.**
Cambia: `ontology-bridge/what_if.cljc` arma ops y consulta el valor hipotético en vez de copiar el
mapa. Se borra: `prop-ids` y el diff a mano del mapa. Depende de: C1. Valida: sus tests, con la
misma respuesta. Decide JP: nada.

### D. El esquema dice CRAB

**D1. La relación y el contexto son entidades.**
Cambia: `:prop/r` y `:prop/context` pasan a ref; relaciones y contextos salen de `:blob/*` a
entidades. Es cambio de esquema: `schema-version` sube y la base se rehace desde los archivos
(hoy la versión distinta da una excepción, `database/core.cljc:136`: hay que apartar y rehacer).
Hay 3 contextos en uso sin declarar (`kimun.architecture`, `kimun.vocab`, `kimun.hierarchy`) y una
relación (`isa`): la ref los crea como entidades sin más datos.
Se borra: la comparación por string de relación y contexto en las consultas.
Depende de: A0. Va antes o junto con A1.
Valida: las consultas de `consultas.edn` forma `:nativa` (medido: mismas filas).
Decide JP: nada en la forma; el momento respecto de B4 (rehacer la base bota la historia).

**D2. La firma de una relación es dato.**
Cambia: nada en el esquema. Una consulta dice qué proposiciones no cumplen el `rdfs:domain` de su
relación: 5396 proposiciones tienen relación con dominio; 4666 no tienen el tipo directo y 1442
tampoco por `subClassOf*` (145–160 ms y 530–590 ms). Esa cifra no es un hallazgo sobre el repo:
dice que hoy nadie exige la firma.
Depende de: D1. Valida: la misma cuenta contra pyshacl sobre un caso chico (es E3 y L3).
Decide JP: si la firma es restricción (rechaza) o solo informa; es de la capa G (sentido).

**D3. RAB separado de CRAB.** Es decisión (§6, 8). Medido: 12.251 RAB para 12.254 CRAB; el RAB
cuesta 5 datoms por proposición (61.255 de 329.884); una tupla compuesta única sobre refs funciona
y rechaza el duplicado, pero no hace upsert, así que el RAB necesita su id propio igual. El id del
CRAB puede quedar como está (`digest {:r :a :b :context}`): el RAB se agrega al lado sin cambiar
ningún id.

**D4. Jerarquía de contextos y transporte como datos.**
Cambia: `:context/parent` y entidades de regla de transporte; «visible en C» es una regla Datalog
que solo cruza de contexto por una regla de transporte (medido con una jerarquía sintética: 1116
propias, 1121 visibles con una regla, 5–8 ms; sin regla, visibles = propias).
Depende de: D1. Valida: ninguna consulta de `visible` devuelve una proposición de otro contexto sin
regla que la traiga.
Decide JP: de dónde sale la jerarquía (hoy los contextos son planos y solo el nombre con puntos
sugiere una) y cómo se declara una regla de transporte (§6, 9).

**D5. Las alineaciones se consultan en el motor.**
Cambia: una regla `same` sobre `owl:equivalentClass`, `owl:equivalentProperty` y `skos:exactMatch`.
En este repo hay 5 `equivalentClass` y 2 `equivalentProperty` (medido: 10 pares simétricos, 1,2 ms).
Depende de: D1. Valida: contra owlrl en un caso chico (E3). Decide JP: nada.

**D6. `:why`, `:fingerprint`, las fuentes y las actividades salen del EDN opaco.**
Cambia: atributos para lo que hoy cae en `extra-edn` (`:term/iri?`, tipo de literal no string,
`:prop/source` como ref) y para `:why` y `:fingerprint`; las actividades pasan de blob a entidades
`:activity/*`, que ya tienen esquema en `datom-mapping` y nadie emite.
Se borra: `overrides`, `override`, `:prop/extra-edn`, `:anchoring/extra-edn`.
Depende de: A0. Valida: ninguna proposición de este repo necesita `extra-edn` (hoy 8029).
Decide JP: nada. Límite: un `:why` de más de 4096 caracteres no cabe en un atributo (medido:
4096 entra, 4097 da `Item too large`); sigue haciendo falta el sustituto de `database/stand-in`.

**D7. Fuente, revisión y ocurrencia como entidades.**
Cambia: el anchoring apunta a una ocurrencia, que apunta a una revisión de una fuente. Costo
medido: 30 fuentes, 30 revisiones y 4581 ocurrencias para 12.227 anchorings, 26.000 datoms. La
prueba tomó como fuente el archivo del anchoring; la fuente leída de lo `:observed` es
`:source {:path}` (575 rutas), así que la cuenta real de fuentes es esa (inferido, no vuelto a
medir).
Depende de: D6. Valida: «¿qué dice esta fuente?» es un `pull` desde la fuente (medido: 0,3–0,6 ms
el pull de una proposición con relación, contexto, fuente, ocurrencia y revisión).
Decide JP: qué identifica una revisión cuando el archivo no está commiteado (§6, 10).

**D8. El árbol estructural de cada revisión.** Es decisión (§6, 11). No lo medí: hoy la raíz Merkle
es un string en la transacción y el árbol no se guarda en ningún lado, así que no hay datos reales
con que probar dónde cabe.

## 5. Orden de cortes

Cada línea es una tarea escribible. Entre paréntesis, de qué depende.

1. **T1 · D1+D6a: relación y contexto como refs, y fuera `extra-edn`.** Esquema nuevo, relaciones
   y contextos como entidades, atributos para lo que hoy cae en `extra-edn`. (—)
2. **T2 · A3+A4: una transacción por publicación.** `:db/cas` sobre la cabeza, `retractEntity`,
   lote único, carga inicial por fases con la cabeza al final. (—; conviene tras T1 para no
   reescribir `prop-ops` dos veces)
3. **T3 · B1: la transacción dice quién, por qué y con qué lote.** (T2)
4. **T4 · A1: `d-q` y `d-pull` leen la base publicada.** (T1, T2)
5. **T5 · A5: la interface de `database` son las seis operaciones.** (T4)
6. **T6 · B2: qué cambió entre dos publicaciones.** (T3)
7. **T7 · B3: consultar como estaba en una publicación.** (T4, T3)
8. **T8 · C1: validar sobre el valor hipotético.** (T4, T2)
9. **T9 · C2: `what-if` con `with`.** (T8)
10. **T10… · A2: un lector del mapa por tarea.** Primero los que solo leen (T4); los que validan,
    después de T8. La última borra `:propositions`.
11. **T11 · D6b: `:why`, `:fingerprint` y actividades como atributos y entidades.** (T1)
12. **T12 · D7: fuente, revisión y ocurrencia.** (T11; decisión 10)
13. **T13 · D4: jerarquía de contextos y transporte.** (T1; decisión 9)
14. **T14 · D5: alineaciones como regla.** (T1, T4)
15. **T15 · D2: la firma como consulta.** (T1, T4; su efecto lo decide la capa G)

Esperan decisión: B4 (6), B5 (7), D3 (8), D8 (11). B6 espera a G2.

Dos cosas cambian el orden del plan: D1 sube antes de A1 (si no, `translate` se reescribe dos
veces), y A4 sale con A3 (el mismo cambio en `prop-ops`).

## 6. Decisiones de JP

1. **Leer justo después de escribir**: la consulta espera a que el escritor publique (más lento,
   siempre coherente) o lee lo ya publicado y lo dice. Hoy no se nota porque las consultas leen el
   mapa.
2. **Cabeza esperada**: `:db/cas` (sin código en el classpath, entra en el perfil portable de la
   propuesta) o función de transacción (puede decidir más que comparar, pero exige
   `datomic/ion-config.edn` en el classpath y no es portable a pg_mentat). Recomiendo `:db/cas`.
3. **Lo que queda huérfano** tras una baja (nodos que nadie nombra, RAB sin CRAB): dejarlo
   (identidades inmutables, como hoy los nodos) o limpiarlo en la misma transacción.
4. **Vocabulario de la transacción**: atributos propios `:pub/*` con una proyección a PROV al
   exportar, o los términos de PROV como atributos.
5. **Cómo se nombra una publicación** hacia afuera: lote, commit o fecha.
6. **B4 · ¿la base es derivada o guarda historia que no está en otro lado?** Si es derivada, se
   puede botar y la historia vale desde la última reconstrucción. Si guarda historia, un cambio de
   esquema (T1) necesita migración en vez de rehacer, y «no abre → apartar y rehacer» deja de valer.
   Punto medio: derivada hasta que la capa G guarde veredictos, que no se pueden rederivar.
7. **B5 · Lo calculado**: base aparte que se puede botar, o no guardarlo. `:db/noHistory` no es opción.
8. **D3 · RAB aparte**: (a) no, el CRAB es la única identidad (como hoy); (b) RAB como entidad al
   lado, sin cambiar ids: 5 datoms más por proposición; (c) como pide la propuesta, id del CRAB
   derivado del par (RAB, C): cambia todos los ids y lo que los cite (`:replaces`, anclas a
   proposiciones, `kimun.lock.edn` si cita ids). En este repo solo 3 RAB se comparten entre
   contextos.
9. **D4 · De dónde sale la jerarquía de contextos** y cómo se escribe una regla de transporte.
10. **D7 · Qué identifica una revisión** de un archivo sin commitear: hash del contenido, o commit
    más «sucio».
11. **D8 · Dónde vive el árbol estructural**: en la misma base (más datoms por documento, todo en
    un motor), en otra base Datomic Local, o en archivos direccionados por contenido.

Las decisiones 1 a 4 de `diseno-database-datomic.md` siguen como estaban.

## 7. Cruces con tareas abiertas

- **«Los comandos que solo leen usan la sesión abierta del servicio»**: toca `project-session`
  (`with-read-session`). Con A1 un comando de solo lectura no necesita sesión: necesita el valor de
  la base, que el servicio ya tiene abierto. Si esa tarea sale antes, A2 hereda `with-read-session`
  como único punto donde cambiar el lector; si sale después, parte de su trabajo sobra. Conviene que
  salga antes: no depende de nada de aquí.
- **«Un valor que no se puede volver a leer se rechaza al declararlo»**: toca `datom-mapping` y la
  apertura sobre un store ilegible. D6 (T1 y T11) quita `extra-edn`, que es donde un valor ilegible
  rompe hoy la lectura (`stored.cljc:46-50`, `edn/read-string`); quedan `:anchor/locator-edn` y los
  blobs. Su «rehacer desde los archivos sin perder actividades» choca con la decisión 6: las
  actividades son justo lo que no se rederiva. Que esa tarea fije el punto único de comprobación;
  T1 lo usa.
- **«search responde sin esperar a que se calculen los embeddings»**: no toca la base. Cruza con B5
  y E7: los vectores son lo calculado que más cambia; esta medida dice que no van en la base
  publicada con `noHistory`.

## 8. Medidas

Todo en `runs/research/2026-12-28-crab-datomic/`: `extraer.clj` (con el código de kimun),
`medir.clj` (solo Datomic), `consultas.edn`, `txfn/` (función de transacción y predicado) y
`salida/`. Máquina compartida, una JVM a la vez, 2026-12-28.

```
T=$(mktemp -d /tmp/kimun-crab-XXXXXX); mkdir $T/repo $T/out; git archive HEAD | tar -x -C $T/repo
cd $T/repo && KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter LC_ALL=C.UTF-8 \
  timeout 540 flock /tmp/kimun-bb.lock ~/bin/memcap 3 /usr/bin/time -f 'wall %es maxrss %MkB' \
  clojure -J-Xmx2g -M:dev extraer.clj $T/out consultas.edn                      # salida/extraer.txt
cd $T && LC_ALL=C.UTF-8 timeout 500 flock /tmp/kimun-bb.lock ~/bin/memcap 3 /usr/bin/time -f 'wall %es maxrss %MkB' \
  clojure -J-Xmx2g -Sdeps '{:paths ["<dir>/txfn"] :deps {com.datomic/local {:mvn/version "1.0.301"}}}' \
  -M medir.clj <hoy|cargar|reabrir|bordes|bordes2> $T/out consultas.edn       # salida/<fase>.txt
```

### 8.1 Los datos (`extraer.txt`)

```
:props 12254 · :how {:observed 11212, :declared 1015, :calculated 27} · :distinct-rab 12251
:relations 488 · :contexts-declared 17 · contextos en uso 20
:graph-query {:count-by-rel {:rows 123, :ms [4329.9 60.2 31.5]} :join-anchor {:rows 5368, :ms [72.4 56.3 69.8]}
              :two-hop {:rows 1026, :ms [47.5 43.7 38.6]} :declared {:rows 1015, :ms [21.5 15.8 12.1]}
              :not-clause {:rows 22, :ms [31.4 16.9 16.0]} :by-context {:rows 20, :ms [31.1 26.8 23.4]}
              :recursive {:rows 144, :ms [2612.3 2332.7 2576.3]}}
:publish-ms [6864.8 2153.4 1681.5]      (graph-store: todo; sin sh.clj, 1116 menos; de vuelta y 50 líneas movidas)
wall 39.99s maxrss 999924kB
```

Con `bb` sobre `data.edn` (script de un uso, no guardado): claves de las proposiciones
`:r :a :b :context :id :at :how :by` en las 12.254 y `:source` en 6899; ninguna trae `:why`,
`:fingerprint`, `:also-at` ni `:rev`. Archivos distintos en `:at` 30; rutas distintas en `:source`
575; 6682 proposiciones con `:source` distinta de su `:at`.

### 8.2 La base que se escribe hoy (`hoy.txt`)

```
connect ms 614.3 · du 20M · datoms 286901            (db-stats cuenta también los retractados)
transacciones con :pub/head: 3 · transacciones en total: 36
atributos de la transacción de una publicación: {:db/txInstant … :pub/head "head-1", :pub/files-root "root-1", :pub/rules "rules-1"}
proposiciones 12254 · con :prop/extra-edn: 8029 · anchorings: 12227 · con :anchoring/extra-edn: 0
claves dentro de :prop/extra-edn: {:source 6899, :a 1457, :b 1772}
blobs: 578 trozos, 195456 caracteres
  by-context    filas    20  iguales true  ms [51.1 48.4 41.1]
  count-by-rel  filas   123  iguales true  ms [55.4 90.2 68.5]
  declared      filas  1015  iguales true  ms [22.7 23.8 16.0]
  join-anchor   filas  5368  iguales true  ms [116.5 135.8 142.8]
  not-clause    filas    22  iguales true  ms [27.9 27.9 25.2]      (reescrita; ver abajo)
  recursive     filas   144  iguales true  ms [8630.3 8541.1 7884.3]
  recursive-a-primero  144   iguales true  ms [200.4 186.0 207.7]
  two-hop       filas  1026  iguales true  ms [31.9 34.8 35.3]
entidades con :prop/id y sin :prop/r — tras pub 1: 0 · tras pub 2: 1116 · tras pub 3: 0
  qué atributos le quedan a una: {:entity/id "prop:98e8…", :entity/kind :proposition, :prop/id "98e8…"}
history, altas y bajas de :prop/r entre pub 1 y pub 2: {false 1116} ms 51.8 · entre pub 2 y pub 3: {true 1116} ms 46.2
  (cuántas transacciones hay entre pub 1 y pub 2: 6)
wall 43.54s maxrss 739152kB
```

El texto `:vista` de `not-clause` falla tal cual:
`:db.error/insufficient-binding [?p] not bound in not clause: (not-join [?p ?e] [?p :prop/a ?e])`.

### 8.3 Lectura con refs nativas (`cargar.txt`)

```
entidades: {:nodes 6809, :relations 489, :contexts 26, :contexts-synthetic 6, :rabs 12251, :props 12254,
            :anchorings 12227, :sources 30, :occurrences 4581} · strings de más de 4096 caracteres: 0
pub 1: carga 11785.7 ms, 329393 datoms en 19 transacciones; transacción final {:t 29, :datoms 10, :ms 8.4}
datoms 329884 · du 13M · heap usado MB 72
  by-context    nativa filas    20 iguales true ms [47.9 41.6 37.8]
  count-by-rel  nativa filas   123 iguales true ms [51.5 42.9 34.4]        rab: [139.5 128.7 129.5]
  declared      nativa filas  1015 iguales true ms [15.0 23.3 14.3]
  join-anchor   nativa filas  5368 iguales true ms [136.3 167.0 135.0]     rab: [141.4 106.6 85.4]
  not-clause    nativa filas    22 iguales true ms [25.6 28.2 28.3]
  recursive     nativa filas   144 iguales true ms [7705.5 7660.7 7814.2]
  recursive-a-primero  filas   144 iguales true ms [276.3 276.0 298.9]
  two-hop       nativa filas  1026 iguales true ms [51.8 47.7 46.3]        rab: [44.6 42.8 45.4]
pull de term:kimun.project-session.core · :prop/_a 17 (consulta: 17) · :prop/_b 1 (consulta: 1) · ms [1.8 1.8 1.6]
pull de una proposición con su relación, contexto, fuente y ocurrencia: ms [0.6 0.3 0.3]
pull de las 12254 proposiciones, una por una: ms 987.8
```

`recursive` y `recursive-a-primero` son la misma pregunta; la segunda pone primero, en cada regla,
la cláusula del argumento ya ligado.

### 8.4 Publicar, cabeza y especulación (`cargar.txt`)

```
C1. d/with de la publicación 2 (2232 ops): 1329.8 ms · 21205 datoms · validar sobre el valor hipotético (3 consultas): 192.1 ms
    la base real no se movió: t 30 = t antes 30 · proposiciones reales 12254
    d/with de un alta y una consulta acotada a la transacción hipotética: 1.0 + 33.2 ms
    d/with sobre el resultado de otro d/with: 0.6 ms
pub 2 (quita 1116 proposiciones y sus anchorings): {:t 31, :datoms 21216, :ms 1272.2}
A4. tras pub 2: con :entity/id de proposición y sin :prop/r = 0 · anchorings sin proposición = 0
    nodos que ya nadie nombra: 490 · antes de pub 2: 0 · RAB sin CRAB: 1116
A3. publicar con la cabeza vieja (29, la real es 31): :db.error/cas-failed Compare failed: 29 31
    quedó algo de esa transacción: [] · t 31 = t de pub 2 31
A3. reenviar el lote batch-2: :db.error/unique-conflict Unique conflict: :pub/batch, value: batch-2 already held by: 13194139533343
A3. función de transacción (classpath + ion-config.edn), cabeza vieja: "la cabeza cambió" (:cognitect.anomalies/conflict)
    misma función, cabeza correcta, sobre d/with: :ok
pub 3 (vuelven 1116 y se mueven 50 líneas): {:t 34, :datoms 17968, :ms 665.7}
```

### 8.5 Tiempo (`cargar.txt`, `reabrir-*.txt`)

```
B1. {:pub/batch "batch-2", :pub/head "head-2", :pub/by "agente-x", :pub/why "se quitó resources/kimun/vocab/sh.clj", :pub/activity "urn:kimun:activity:2", :db/txInstant …}
    publicaciones de agente-x: ms [1.0 0.7 0.3]
B2. history por lote, pub 2: {false 1116} ms 27.2 · iguales a las quitadas: true
    history por lote, pub 3: {} ms 23.9          (la prueba creó las entidades de la vuelta en transacciones previas sin lote)
    history por rango de transacción (pub 2, pub 3]: {true 1116} ms 37.9
    anchorings de pub 3, líneas: {false 50, true 1166} ms 40.5
    diferencia de conjuntos entre as-of pub 1 y as-of pub 2 [bajas altas]: [1116 0] ms 117.1
    tx-range (pub 1, pub 2]: 2 transacciones, 21221 datoms ms 93.4
    since pub 1: 1116 ms 39.3 · since pub 2: 1116 ms 25.8      (solo lo afirmado después: las bajas de pub 2 no salen)
    causa de cada baja, en la misma consulta: ms [33.2 32.4 27.8]
B3. count-by-rel ahora: 12254 ms [39.0 42.6 40.8] · as-of pub 2: 11138 ms [41.0 39.6 43.7] · as-of pub 1: 12254 ms [39.7 39.3 38.6]
    lector por la cabeza: as-of (:head/t) = 34 → 12254
tras 3 publicaciones: datoms 375774 · du 15M · wall 62.62s maxrss 792344kB
```

La fila vacía de «history por lote, pub 3» es el caso a evitar: una publicación en varias
transacciones sin lote en cada una no se encuentra por lote. En una sola transacción las entidades
nuevas se nombran con tempid, como ya hace `in-one-tx` (`database/core.cljc:328-344`).

### 8.6 CRAB en el motor (`cargar.txt`, `cargar-d2-oom.txt`)

```
D1. relaciones declaradas: 489 · usadas como r: 123 · usadas como r que además son A de alguna proposición: 82 · contextos que son A: 0
    dominio (rdfs:domain) de las relaciones en uso, un join nativo: 37 filas, ms [18.3 15.6 15.6]
D2. proposiciones cuya relación tiene rdfs:domain: 5396
    sin tipo directo: 4666 ms [152.6 144.3 158.8]
    sin tipo directo ni por subClassOf* (regla recursiva): 1442 ms [533.5 593.6]
D4. ancestros de vocab.sh: #{["vocab"]}                    (jerarquía sintética: prefijo del nombre)
    proposiciones de vocab.sh: 1116 · visibles con la regla (subClassOf de vocab.rdfs): 1121 ms [7.4 6.7 7.7]
    sin regla de transporte, visibles en vocab.owl: 449 = propias: 449
D5. pares (simétricos): 10 ms [1.2 1.2 1.3] · proposiciones sobre el término alineado: 37
```

La primera versión de la consulta de D2, con `[?t :prop/r ?ty]` antes de `[?t :prop/a ?a]` dentro
del `not-join`, terminó dos veces en `java.lang.OutOfMemoryError: Java heap space` con `-Xmx2g`
(wall 89 s y 100 s, maxrss 2,4 GB; `cargar-d2-oom.txt`).

### 8.7 Reabrir en otro proceso (`reabrir-1.txt`, `-2`, `-3`)

```
1ª (la fase cargar salió sin soltar la base):
   connect 8224.0 ms · primera consulta 182.3 ms · as-of pub 2 72.4 ms · history pub 2 75.8 ms · du 25M · maxrss 1476332kB
2ª: connect 406.9 ms · primera consulta 154.6 ms · as-of pub 2 58.8 ms · history pub 2 41.9 ms · wall 5.08s maxrss 289072kB
3ª (tras release-db): connect 631.5 ms · primera consulta 226.5 ms · wall 5.69s maxrss 306764kB
```

La primera apertura después de una carga sin indexar paga 8 s y 1,5 GB, y deja la base en 25 MB;
las siguientes, medio segundo.

### 8.8 Bordes (`bordes.txt`, `bordes2.txt`)

```
una transacción de 20000 entidades (80000 datoms): :ok ms 1377.0
una transacción de 30000 entidades (120000 datoms): "Tx too large" (:cognitect.anomalies/incorrect)
string de 4096: :ok · de 4097: "Item too large"
tupla :rab/rab [:rab/r :rab/a :rab/b] única: esquema :ok · primer RAB :ok
  el mismo RAB otra vez, sin id propio: :db.error/unique-conflict Unique conflict: :rab/rab, value: [… … …] already held by: …
:db/ensure con predicado de entidad, RAB incompleto: :db.error/entity-attr Entity … missing attributes (:rab/b) of spec :rab/guard
con-historia: 30 reescrituras de 2000 valores en 13361.1 ms · datoms de :calc/value en history 118000 · du 25M
sin-historia (:db/noHistory true): 12995.4 ms · datoms de :calc/value en history 118000 · du 25M
tras cerrar y abrir: con-historia 118000, du 28M · sin-historia 118000, du 28M
```

## 9. Lo que no medí

- `publish!` con la validación de `graph` y los hooks reales delante (C1 de punta a punta): medí
  `d/with` y consultas, no los hooks.
- El costo de A1 en el servicio completo (sesión abierta, escritor en su hilo, consulta que espera).
- Historia de muchas publicaciones: tres. No sé cómo crecen `history` y el disco con cientos.
- Un proyecto más grande que este repo (el clon de deskops de las tareas cruzadas).
- La jerarquía de contextos real: no existe; la de la prueba es sintética.
- D7 con la fuente leída (`:source {:path}`) en vez del archivo del anchoring, y revisiones reales
  (la prueba usa el número de publicación como revisión).
- D8: no hay árbol guardado con que probar.
- `subclass*` como regla del motor contra `kimun.graph.hierarchy`: es E2.
- Por qué `:a` y `:b` caen en `extra-edn`, forma por forma: conté cuántas, no cuáles.
- Varias ramas abiertas a la vez y el tope de un proceso por almacén: ya medido en
  `diseno-database-datomic.md`, no repetido.
