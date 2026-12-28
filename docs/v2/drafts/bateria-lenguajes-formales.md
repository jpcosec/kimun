---
estado: borrador
posee: diseño no decidido (la batería de lenguajes formales, nodo L1 del plan del grafo contextual)
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md, docs/v2/17-estandares.md, docs/v2/14-juego-del-lenguaje.md, docs/v2/tests/wittgenstein-manifest.md]
al: 2026-12-28
---

# La batería de lenguajes formales

> Borrador de diseño (2026-12-28, `task-disenar-la-bateria-de-lenguajes-formales-que-prueba-lo-que-crab-puede-expresar-y-ejecutar`).
> No es autoridad, no escribe los casos y no cambia código. Lo que dice de kimun sale de leer `main`
> en `cc5af846`, sin correr tests ni JVM: cada afirmación trae su ruta y su test. Lo que dice de
> wittgenstein sale de leer `/home/jp/proyectos/wittgenstein` en `b8e6285b`, también sin correrlo.

## 1. De dónde sale y qué afirma

JP, 2026-12-28 (`runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md`, último intercambio):
«shacl, owl, shrdlu, eliza son básicamente "tests" de la capacidad de crab […] crab es una especie
de lenguaje madre de ellos. Una especie de lisp vectorial». La respuesta de esa conversación agregó
la lista de diez formalismos y los tres niveles; esa conversación no es autoridad, y su asistente
leyó el código sin correrlo.

La hipótesis que la batería pone a prueba: una proposición en contexto `(C R A B)` más un conjunto
chico de operaciones alcanza para expresar y ejecutar cada formalismo. La batería no la da por
cierta: cada caso que no sale nombra la operación que le falta al núcleo, y ese resultado vale
tanto como uno que sale.

Este borrador es el nodo L1 del plan (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`);
los casos son L2 a L9.

## 2. Los tres niveles

No se implican: un formalismo puede quedar representado y no ejecutarse, o ejecutarse igual sobre
un caso sin que su significado se conserve en general.

| Nivel | Pregunta | Cómo se mide | Qué no cuenta |
|---|---|---|---|
| **1. Representa** | ¿El caso entero queda escrito como proposiciones? | Un traductor formalismo → proposiciones, total sobre el caso: lo que no puede escribir sale en `:lost` con su origen, como ya hace `kimun.vocabulary.compiler`. Pasa con `:lost` vacío | Un pedazo del formalismo guardado como texto opaco dentro de un literal (una regla, una condición o un patrón en un string) |
| **2. Conserva el significado** | ¿Se puede volver al formalismo sin perder ni agregar? | Ida y vuelta formalismo → proposiciones → formalismo, comparada con la equivalencia del propio formalismo (isomorfismo de grafos en RDF, cláusulas salvo renombre de variables en Prolog, `equal` en Lisp). Más un control negativo por formalismo: una distinción suya que no se puede aplastar | Que el texto de vuelta sea idéntico byte a byte |
| **3. Ejecuta igual** | ¿Las operaciones del núcleo dan lo que da la implementación de referencia? | El mismo caso corre en el oráculo y en el núcleo; se compara el resultado observable en la forma que el formalismo define (conjunto, multiconjunto, secuencia o traza) | Mandar el caso al oráculo y devolver su respuesta: eso es delegar |

La última celda importa para leer el estado de hoy: kimun ya valida con SHACL, consulta con SPARQL y
razona con OWL RL, pero lo hace mandando el grafo como texto al mismo programa que aquí sirve de
oráculo (`adapters/semantic/kimun_semantic/ops.py`). Para esta batería eso es nivel 3 **delegado**,
no nivel 3.

**El núcleo** contra el que se mide son las seis operaciones del nodo A5 del plan (`q`, `pull`,
`with`, `transact`, `as-of`, `history`) más las reglas Datalog. Cuál es el motor que «ejecuta» es
decisión de JP (§7, decisión 1).

**Registro del resultado.** Cada caso por nivel deja uno de los resultados de EARL (`passed`,
`failed`, `cantTell`, `inapplicable`, `untested`); el vocabulario ya está compilado
(`docs/v2/17-estandares.md` §2). Es una propuesta: cruza con el nodo G5.

## 3. Resumen

«Hoy» dice qué hay en `main`, por nivel: **sí**, **parcial**, **delegado** (lo hace el oráculo) o
**no**. El detalle y las rutas están en §4.

| # | Formalismo | Capacidad que prueba | Oráculo | Hoy: representa | Hoy: conserva | Hoy: ejecuta | Nodo |
|---|---|---|---|---|---|---|---|
| 1 | RDF | relación binaria con identidad global, literales y grafo nombrado | rdflib (`isomorphic`) | sí | parcial | no aplica | L2 |
| 2 | SKOS | taxonomía, clausura y correspondencia entre vocabularios | owlrl sobre la ontología de SKOS; `skos:broader+` en pyoxigraph | sí | parcial | parcial | L2 |
| 3 | SPARQL | álgebra de consulta: unión opcional, alternativa, caminos, agregados, negación | pyoxigraph | no | no | delegado | L4 |
| 4 | SHACL | validación de mundo cerrado con reporte | pyshacl | sí | parcial | delegado | L3 |
| 5 | OWL RL | inferencia por reglas en mundo abierto | owlrl | sí | parcial | delegado (solo `subClassOf` es propio) | L3 |
| 6 | SCXML | estado, evento, transición y traza | por elegir (§7, decisión 3) | parcial | no | parcial | L5 |
| 7 | Prolog | unificación sobre términos, recursión y resolución con orden | por elegir | no | no | parcial (solo el fragmento Datalog) | L6 |
| 8 | ELIZA | patrones sobre secuencias, reescritura y estado de la conversación | por elegir | no | no | no | L7 |
| 9 | Lisp | composición, evaluación y código como datos | `sbcl` | no | no | no | L9 |
| 10 | SHRDLU | contexto del discurso, planificación, acción y explicación | pruebas del prototipo de wittgenstein; un planificador para los bloques | no | no | no | L8 |

## 4. Por formalismo

Cada caso mínimo es lo más chico que ejerce la capacidad y un control negativo. Los resultados
esperados que se escriben aquí salen de la definición del formalismo; el caso escrito (L2 a L9) los
fija corriendo el oráculo, y si difieren manda el oráculo.

### 4.1 RDF

- **Capacidad:** una relación binaria entre cosas con identidad global (IRI), valores con tipo y con
  idioma, nodos sin nombre, listas, y el grafo nombrado como contexto: es el `C` de `(C R A B)`.
- **Caso mínimo.** Entrada, un TriG con dos grafos nombrados y, entre los dos: una tripleta entre
  IRIs, un literal con tipo (`"42"^^xsd:integer`), uno con idioma (`"hola"@es`), un nodo en blanco
  usado dos veces y una `rdf:List` de tres elementos. Esperado: TriG → proposiciones → TriG da un
  conjunto de datos isomorfo, grafo por grafo. Control negativo: la misma tripleta en los dos grafos
  son dos proposiciones, y sacarla de uno no la saca del otro.
- **Oráculo:** rdflib, `rdflib.compare.isomorphic`, ya expuesto como la operación `isomorphic` del
  adaptador (`adapters/semantic/kimun_semantic/ops.py`, `isomorphic_op`; versiones en
  `adapters/semantic/requirements.txt`).
- **Niveles.** 1: `:lost` vacío. 2: `isomorphic` verdadero y el control negativo. 3: no aplica, RDF
  no tiene operaciones propias; la consecuencia simple queda cubierta por SPARQL (4.3).
- **Hoy en kimun.** De RDF a proposiciones: `components/vocabulary/src/kimun/vocabulary/compiler.cljc`
  (listas, nodos en blanco, literales y `:lost`), test `compile-mini-vocab-handles-all-features-deterministically`
  (`components/vocabulary/test/kimun/vocabulary/compiler_test.cljc`). De proposiciones a RDF:
  `components/rdf/src/kimun/rdf/turtle.cljc`, con sus reglas como datos y un `:reversible` por regla
  (test `rules-are-data`); dos reglas se declaran no reversibles, `:def-type` y `:anchor`
  (`awk '/\{:id /{id=$2} /:reversible false/{print id}' components/rdf/src/kimun/rdf/turtle.cljc`,
  2026-12-28). La salida se compara contra rdflib en `isomorphic-round-trip-of-the-compiler`
  (`components/semantic-engine/test/kimun/semantic_engine/process_test.cljc`) y las IRIs se invierten
  en `iri->ref-inverts-every-rule` (`components/rdf/test/kimun/rdf/iri_test.cljc`). No encontré un
  test que haga la vuelta completa de un TriG cualquiera: el compilador de vocabularios escribe un
  contexto `vocab.<p>`, no un conjunto de datos con varios grafos.
- **Qué falta al núcleo:** ninguna operación. Falta esquema: el contexto y la relación son strings
  (`runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md`, «Esquema»), así que no se puede
  predicar sobre un grafo nombrado (nodo D1).
- **Depende de:** L1. El control negativo completo, de D1.

### 4.2 SKOS

- **Capacidad:** organizar conceptos en una taxonomía, cerrarla hacia arriba y alinear dos
  vocabularios sin fundirlos.
- **Caso mínimo.** Entrada: un esquema con `(skos/broader a b)`, `(skos/broader b c)`,
  `(skos/exactMatch c x)` con `x` en otro esquema, y `(skos/related a d)`. Esperado:
  `skos:broaderTransitive` de `a` es `{b, c}`; `(skos/narrower b a)` se deduce por inversa;
  `(skos/exactMatch x c)` se deduce por simetría. Controles negativos: `(skos/broader a c)` **no**
  se deduce, porque `broader` no es transitiva y solo lo es `broaderTransitive`; y agregar
  `(skos/related a c)` rompe la condición de integridad S27 de la recomendación (`related` es
  disjunta de `broaderTransitive`).
- **Oráculo:** owlrl sobre los datos más la ontología de SKOS (`resources/kimun/vocab/sources/skos.rdf`),
  que es la que declara la transitividad, la inversa y la simetría; y para la clausura sola,
  `skos:broader+` en pyoxigraph. Los dos ya corren por el adaptador (`reason_op`, `sparql_op`). S27
  no la da owlrl: se escribe como forma SHACL y la juzga pyshacl.
- **Niveles.** 1: el esquema y sus etiquetas con idioma quedan como proposiciones. 2: ida y vuelta
  isomorfa y el control de `broader`. 3: el conjunto de proposiciones deducidas es el de owlrl,
  calculado con reglas del motor.
- **Hoy en kimun.** `components/typing/src/kimun/typing/members.cljc` recorre `broader` y `narrower`
  transitivamente y une por `exactMatch`, en código y no como regla (test `members-under-a-concept`,
  `bases/cli/test/kimun/cli/sdk/graph_test.cljc`); `components/reference/src/kimun/reference/core.cljc`
  lee `exactMatch` y `closeMatch` entre stores. El vocabulario está compilado
  (`resources/kimun/vocab/skos.clj`). Las condiciones de integridad no se comprueban en ninguna parte
  que yo haya encontrado.
- **Qué falta al núcleo:** las reglas de un vocabulario guardadas como datos y aplicadas por el motor
  (nodo E2); hoy la clausura está escrita a mano en un componente. Y consultar las alineaciones en
  el motor (D5).
- **Depende de:** L1; el nivel 3, de E2.

### 4.3 SPARQL

- **Capacidad:** el álgebra de consulta sobre el grafo: patrón básico, unión opcional (`OPTIONAL`),
  alternativa (`UNION`), filtro, camino de propiedad, agregado, negación y el grafo como variable.
- **Caso mínimo.** Entrada: un conjunto de datos de dos grafos con tres personas, de las que una no
  tiene correo y dos comparten nombre, y una cadena `knows` de tres pasos. Siete consultas, una por
  operador:
  1. patrón básico con dos tripletas unidas;
  2. `OPTIONAL` del correo: tres filas, una con la variable sin ligar;
  3. `UNION` de dos patrones;
  4. `knows+` desde el primero: los tres siguientes; y `knows*`, que además lo incluye a él;
  5. `COUNT` agrupado por nombre: el nombre repetido cuenta 2;
  6. `FILTER NOT EXISTS` del correo: la persona sin correo;
  7. `GRAPH ?g`: cada fila dice de qué grafo sale.
  Control negativo: `SELECT ?nombre` sin `DISTINCT` devuelve el nombre repetido dos veces. SPARQL
  responde multiconjuntos y Datalog conjuntos.
- **Oráculo:** pyoxigraph, por `sparql_op` del adaptador. La suite de conformidad de SPARQL 1.1 del
  W3C es la extensión (§7, decisión 5).
- **Niveles.** 1: la consulta misma, su álgebra, escrita como proposiciones; hoy una consulta es un
  string. 2: álgebra → proposiciones → álgebra equivalente. 3: el mismo multiconjunto de soluciones,
  sin mirar el orden salvo con `ORDER BY`, respondido por `q`.
- **Hoy en kimun.** SPARQL corre en pyoxigraph sobre la proyección TriG del grafo
  (`components/sparql/src/kimun/sparql/core.cljc`, test `sparql-forms-literals-contexts-and-looked`).
  Datalog corre aparte sobre una vista en memoria (`components/graph-query/src/kimun/graph_query/core.cljc`);
  su test de paridad, `answers-of-the-repository-queries`
  (`components/graph-query/test/kimun/graph_query/parity_test.cljc`), compara contra el evaluador
  que `graph-query` reemplazó, no contra SPARQL. Ningún test hace la misma pregunta por los dos lados.
  El traductor de consultas admite reglas (`%`), `not`, `not-join`, `or`, `or-join`, `:with` y los
  agregados `count`, `count-distinct`, `sum`, `min`, `max`, `avg` y `distinct`
  (`components/graph-query/src/kimun/graph_query/translate.cljc`).
- **Qué falta al núcleo:** la unión opcional, porque no hay valor por defecto para lo que no liga
  (`get-else` y `missing?` no están en la lista de `translate.cljc`); el camino de cero pasos (`*`),
  que una regla recursiva no da sola; y `CONSTRUCT`, que es una consulta cuyo resultado son
  proposiciones (cruza con `with`). Las consultas 1, 3, 5, 6 y 7 se pueden escribir con lo que
  `translate.cljc` admite hoy; no lo corrí.
- **Depende de:** L1 y E4 según el plan. Observación: el caso de nivel 3 sobre las consultas 1, 3,
  5, 6 y 7 no necesita E4, porque los dos lados existen hoy; sirve para medir antes de decidir E4.

### 4.4 SHACL

- **Capacidad:** validar un grafo contra formas, en mundo cerrado, y decir qué nodo falla, en qué
  propiedad y por qué restricción.
- **Caso mínimo.** Entrada: una `sh:NodeShape` con `sh:targetClass ex:Persona` y una propiedad
  `ex:nombre` con `sh:minCount 1`, `sh:maxCount 1` y `sh:datatype xsd:string`; datos con tres
  personas: una con un nombre, una sin nombre y una con dos. Esperado: `conforms` falso y dos
  resultados, cada uno con su `sh:focusNode`, `sh:resultPath ex:nombre` y su
  `sh:sourceConstraintComponent` (`sh:MinCountConstraintComponent` y `sh:MaxCountConstraintComponent`).
  Segundo paso: una instancia de una subclase de `ex:Persona` también se juzga. Control negativo: un
  nodo sin tipo `ex:Persona` y sin nombre no produce resultado; y que la forma pase no vuelve
  verdadero al hecho (nodo G5).
- **Oráculo:** pyshacl, `validate(inference="none", advanced=True)`, como en `validate_op` del
  adaptador. La suite `data-shapes` del W3C es la extensión.
- **Niveles.** 1: las formas como proposiciones. 2: el grafo de formas vuelve isomorfo, y el reporte
  es RDF que también vuelve. 3: el mismo conjunto de resultados (nodo, camino, componente),
  calculado con `q` sobre el valor que se valida.
- **Hoy en kimun.** Las formas ya son proposiciones con `vocab.sh` y se validan mandándolas a pyshacl
  (`components/shacl/src/kimun/shacl/core.cljc`; tests `def-type-and-direct-nodeshape-validate-with-pyshacl`,
  `a-failing-sh-node-reports-only-the-outer-shape` y `logical-constraints-and-paths-take-rdf-lists-of-anonymous-shapes`,
  `components/shacl/test/kimun/shacl/core_test.cljc`; del lado Python, `test_validate_conforms_and_violation`,
  `adapters/semantic/tests/test_reason_validate.py`). Nada de SHACL se evalúa en el motor propio.
- **Qué falta al núcleo:** compilar una forma a consulta (E3): la cardinalidad sale con `count` y la
  ausencia con `not`, que ya están; los caminos (`sh:inversePath`, `sh:zeroOrMorePath`, secuencias en
  `rdf:List`) piden reglas recursivas y recorrer listas; `sh:node` pide recursión entre formas. Y
  validar sobre el valor hipotético antes de publicar (`with`, nodo C1).
- **Depende de:** L1 y E3.

### 4.5 OWL RL

- **Capacidad:** deducir hechos nuevos con las reglas del perfil RL, en mundo abierto: lo que no
  está no es falso.
- **Caso mínimo.** Entrada: `(rdfs/subClassOf Autora Persona)`, `(rdfs/domain escribe Autora)`,
  `(owl/inverseOf escribe escritoPor)`, `(rdf/type parteDe owl/TransitiveProperty)`,
  `(escribe ana libro)`, `(parteDe cap1 libro)` y `(parteDe libro coleccion)`. Esperado, entre lo
  deducido: `(rdf/type ana Autora)`, `(rdf/type ana Persona)`, `(escritoPor libro ana)` y
  `(parteDe cap1 coleccion)`. Controles negativos: no se deduce `(rdf/type libro Persona)`, y
  preguntar si `ana` es `Editora` no responde «falso». Segundo paso: `owl/sameAs` y
  `owl/disjointWith` con un individuo en las dos clases, que es una inconsistencia.
- **Oráculo:** owlrl, `DeductiveClosure(OWLRL_Semantics, axiomatic_triples=False, datatype_axioms=False)`,
  como en `reason_op` del adaptador, con sus mismos filtros (sin nodos en blanco ni la capa de gramática).
- **Niveles.** 1: los axiomas como proposiciones, incluidos los que usan `rdf:List`
  (`owl:intersectionOf`, `owl:propertyChainAxiom`). 2: ida y vuelta isomorfa, y el control del mundo
  abierto. 3: el mismo conjunto de proposiciones deducidas, por reglas del motor llevadas a punto fijo.
- **Hoy en kimun.** `components/reasoner/src/kimun/reasoner/core.cljc` manda el grafo a owlrl y
  escribe lo deducido como `:calculated` en el contexto `kimun.reasoned` (test
  `owlrl-reason-adds-removes-and-respects-corrections`, `components/reasoner/test/kimun/reasoner/core_test.cljc`;
  del lado Python, `test_reason_domain_and_subclass_without_axioms`). Lo único que el motor propio
  cierra es la jerarquía: `components/graph/src/kimun/graph/hierarchy.cljc` y `subclass*` en las
  consultas. El manifiesto de wittgenstein tiene los importadores OWL como diferidos «sin consumidor»
  (`docs/v2/tests/wittgenstein-manifest.md`, `C28`); esta batería sería ese consumidor (§7, decisión 7).
- **Qué falta al núcleo:** las reglas como datos y su punto fijo (E2); guardar con cada deducción sus
  premisas y la regla usada (G4), que owlrl no entrega; la igualdad (`owl/sameAs`), que obliga a
  reescribir identidades; y distinguir desconocido de falso (G2, G3).
- **Depende de:** L1 y E3.

### 4.6 SCXML

- **Capacidad:** comportamiento con estado: un evento, según el estado y una condición, lleva a
  otro estado y escribe; la ejecución deja una traza.
- **Caso mínimo.** Entrada: una máquina con `abierta` (inicial), `en-curso` y `cerrada` (final);
  `abierta —empezar→ en-curso`; `en-curso —cerrar→ cerrada` con una `cond` que pide evidencia y un
  `<assign>` que escribe quién cerró; y la secuencia de eventos `empezar`, `cerrar` (sin evidencia),
  `cerrar` (con evidencia), `empezar`. Esperado: la traza de estados `abierta`, `en-curso`,
  `en-curso`, `cerrada`, `cerrada`, y el valor asignado presente desde el tercer evento. Control
  negativo: un evento que el estado no acepta no cambia nada, y un estado final no toma transiciones.
- **Oráculo:** un intérprete de SCXML que lea el XML del estándar y la suite IRP del W3C. No hay
  ninguno instalado ni elegido (§7, decisión 3). El oráculo lee XML, así que el caso necesita emitir
  la máquina como XML; no encontré emisor ni lector (`grep -rln '<scxml' components bases kimun`,
  2026-12-28, solo da un docstring y un archivo de test).
- **Niveles.** 1: la máquina como proposiciones, sin strings opacos. 2: máquina → XML → máquina. 3: la
  misma traza de configuraciones y los mismos valores del modelo de datos.
- **Hoy en kimun.** La máquina ya se lee de proposiciones `vocab.scxml` y se evalúa de forma pura
  (`components/scxml/src/kimun/scxml/machine.cljc`; tests `a-machine-is-read-from-its-propositions`,
  `transition-evaluates-event-cond-and-sets`, `event-descriptors-follow-scxml` y
  `check-machine-reports-unsound-machines`, `components/scxml/test/kimun/scxml/machine_test.cljc`). El
  paquete `work/flow` la usa de punta a punta (test `a-task-goes-from-open-to-closed-and-only-with-its-evidence`,
  `kimun/packages/work/flow/test/work/flow_test.cljc`). Tres límites que el propio archivo declara:
  toma la semántica y no el XML; deja fuera `<parallel>`, `<history>`, estados compuestos,
  `<onentry>`, `<onexit>`, `<script>`, `<invoke>` y `<send>`; y la `cond` es una consulta Datalog
  guardada como string EDN, que para el nivel 1 es texto opaco. Nunca se comparó contra un
  intérprete de SCXML.
- **Qué falta al núcleo:** que una transición sea una transacción con su PROV y la traza se lea con
  `history` (E5, B1); evaluar la guarda sobre el valor hipotético (C1); la cola de eventos y el paso
  completo del estándar (eventos internos, transiciones sin evento encadenadas), que hoy no existen
  porque el evaluador responde una transición por llamada.
- **Depende de:** L1 y E5.

### 4.7 Prolog

- **Capacidad:** unificación sobre términos con estructura, recursión y resolución con orden:
  varias soluciones, en secuencia, con vuelta atrás.
- **Caso mínimo.** Dos partes, porque separan lo que Datalog ya da de lo que no.
  - (a) `ancestro/2` recursivo sobre cuatro hechos `progenitor/2`; consulta `ancestro(ana, X)`.
    Esperado: el conjunto de descendientes. Es el fragmento Datalog.
  - (b) `append/3` con sus dos cláusulas; consulta `append(X, Y, [a, b])`. Esperado, en este orden:
    `X=[], Y=[a,b]`; `X=[a], Y=[b]`; `X=[a,b], Y=[]`. Necesita términos compuestos y variables dentro
    de la estructura.
  - Control negativo: `\+ progenitor(ana, _)` es negación por falla, o sea mundo cerrado, lo contrario
    del control de OWL RL; y una cláusula recursiva por la izquierda que en Prolog no termina. La
    batería registra la diferencia, no la imita.
- **Oráculo:** un Prolog ISO. `swipl` no está instalado en esta máquina (`which swipl`, 2026-12-28).
  Opciones en §7, decisión 3.
- **Niveles.** 1: cláusulas como proposiciones, con cabeza, cuerpo ordenado, variables y términos
  anidados. 2: programa → proposiciones → programa, igual salvo renombre de variables y **con el
  orden de las cláusulas**. 3: para (a), el mismo conjunto; para (b), la misma secuencia.
- **Hoy en kimun.** Las reglas recursivas pasan a Datomic si vienen con la consulta (`:in $ %`): la
  regla `reach` de `components/graph-query/test/kimun/graph_query/parity_test.cljc` es el caso (a)
  con otro nombre. No se guardan como proposiciones. Las fórmulas anidadas y las reglas con variables
  figuran como ausentes en el manifiesto (`C08`, `C09`, `C25`).
- **Qué falta al núcleo:** reglas guardadas como proposiciones (E6); términos compuestos con
  variables y unificación sobre estructura; crear términos durante la evaluación, con su cota de
  costo, porque el universo deja de ser finito (`C25` ya pide esa cota); y secuencia de soluciones.
  El corte (`!`) no tiene lectura declarativa: se propone dejarlo fuera y registrarlo `inapplicable`.
- **Depende de:** L1 y E2 para (a); (b) además de E6.

### 4.8 ELIZA

- **Capacidad:** reconocer un patrón sobre una secuencia de palabras, descomponerla, rearmar una
  respuesta con sustituciones, elegir la regla por prioridad de palabra clave y recordar entre turnos.
- **Caso mínimo.** Entrada: el guion DOCTOR recortado a las palabras clave que usa el comienzo del
  diálogo publicado por Weizenbaum (CACM 9(1), 1966) y sus tres primeros turnos:
  «Men are all alike.» → «IN WHAT WAY»; «They're always bugging us about something or other.» →
  «CAN YOU THINK OF A SPECIFIC EXAMPLE»; «Well, my boyfriend made me come here.» → «YOUR BOYFRIEND
  MADE YOU COME HERE». El tercero ejerce la descomposición con segmentos y el cambio de persona
  (`my` → `your`, `me` → `you`). Control negativo: repetir una entrada no repite la respuesta, porque
  las reglas de rearmado de una descomposición se usan por turno; eso es estado.
- **Oráculo:** una implementación que reproduzca ese diálogo con el guion original. No hay ninguna en
  kimun ni en wittgenstein (`grep -rli eliza` sobre los dos, 2026-12-28: en wittgenstein solo dos
  artículos del corpus). Hasta elegir una (§7, decisión 3), el oráculo del caso mínimo es el
  diálogo publicado.
- **Niveles.** 1: el guion como proposiciones: palabra clave, rango, descomposición, lista ordenada de
  rearmados y sustituciones. 2: guion → proposiciones → guion con el mismo orden. 3: la misma
  secuencia de respuestas para la misma secuencia de entradas.
- **Hoy en kimun.** Nada. Lo más cercano son `re-find` y `re-matches` como predicados de consulta
  (`components/graph-query/src/kimun/graph_query/translate.cljc`), que es delegar el patrón a una
  expresión regular.
- **Qué falta al núcleo:** casar un patrón con segmentos de largo variable sobre una secuencia
  ordenada (no es una unión de relaciones); instanciar una plantilla con lo casado; elegir por rango;
  y el estado por turno (qué rearmado toca, la memoria), que es una transición como la de SCXML.
- **Depende de:** L1, E6 y, por el estado, E5.

### 4.9 Lisp

- **Capacidad:** una expresión es un dato, se compone con otras y se evalúa; el código se construye y
  se evalúa desde el código.
- **Caso mínimo.** Tres expresiones:
  1. `(eval (list 'car ''(a b)))` → `a`: código armado como dato y evaluado;
  2. `(funcall ((lambda (x) (lambda (y) (cons x y))) 'a) '(b))` → `(a b)`: cierre y entorno;
  3. una función recursiva definida en el caso (concatenar dos listas) aplicada a `(a)` y `(b c)` →
     `(a b c)`.
  Control negativo: `(quote (car x))` no se evalúa; citar y evaluar son distintos. La escritura
  exacta es la del oráculo que se elija (aquí, Common Lisp).
- **Oráculo:** `sbcl`, instalado en esta máquina (`which sbcl`, 2026-12-28). Opción: Clojure, que es
  el lenguaje del repo.
- **Niveles.** 1: la expresión como proposiciones (pares con su primero y su resto), sin guardarla
  como string. 2: expresión → proposiciones → expresión, `equal`. 3: el mismo valor, calculado por
  operaciones del núcleo.
- **Hoy en kimun.** Las declaraciones son Clojure que corre: las evalúa `sci`
  (`components/declaration/src/kimun/declaration/core.cljc`) y el resultado son proposiciones. Eso es
  el anfitrión evaluando Lisp, no el núcleo: la expresión no queda en el grafo, queda lo que produjo.
  Los vectores sí se guardan como colección (`:collection` en `kimun.vocabulary.compiler`, que pliega
  las `rdf:List`). El manifiesto tiene la emisión de S-expresiones como parcial (`C27`).
- **Qué falta al núcleo:** evaluar como operación: aplicar crea un entorno, que aquí sería un contexto
  hijo (contextos como entidades con jerarquía, D1 y D4); la recursión sin cota conocida, que una
  consulta Datalog no da y pide iterar transacciones o crear entidades durante la evaluación; y las
  reglas como proposiciones (E6). El caso 1 es el que mide «código como datos».
- **Depende de:** L1 y E6. La parte «vectorial» de la frase de JP (evaluar sobre matrices `W_i`) es
  el motor de wittgenstein y queda fuera de esta tarea.

### 4.10 SHRDLU

- **Capacidad:** conversar sobre un mundo con contexto (foco, anáfora, aclaración), planificar para
  cumplir una meta, actuar cambiando el mundo y explicar por qué se hizo cada cosa.
- **Caso mínimo.** Dos partes, porque en wittgenstein existe una sola.
  - (a) Diálogo. Los cinco comportamientos de `_origen/matrix-shrdlu-spec/specs/shrdlu.md` en
    wittgenstein: aclaración ante un signo que existe en varios contextos, `why` sobre un hecho
    derivado, definir una regla en caliente, anáfora y elipsis («¿y Z?»), y la consola. Esperado: el
    estado de sesión después de cada turno (foco, último sujeto, objeto y verbo, pendiente) y la
    respuesta estructurada (`ambiguous` con sus candidatos, o el hecho con su ruta y su cita). El
    control negativo es el del manifiesto: confirmar sobre una revisión obsoleta se rechaza sin
    cambiar el estado (`F-W08`, `N-F17`).
  - (b) Bloques. Mundo: `b2` sobre `b1`, `b1` y `b3` sobre la mesa. Orden: «pon `b1` sobre `b3`».
    Esperado: un plan válido (quitar `b2` de encima, luego mover `b1`), el estado final, y
    «¿por qué moviste `b2`?» → para despejar `b1` → para ponerlo sobre `b3`. Control negativo: una
    orden imposible no cambia el mundo.
- **Oráculo.** Para (a), las pruebas del prototipo (`_origen/matrix-shrdlu-spec/matrix/tests/test_shrdlu_dialog.py`
  y las otras `test_shrdlu_*.py`); su spec dice que copia cómo se conversa y **no** el planificador ni
  el mundo de bloques. Para (b) no hay oráculo en ninguno de los dos repos: el SHRDLU original está en
  `_origen/matrix-shrdlu-spec/sources/shrdlu/consoleshrdlu/` como fuente MACLISP con un ejecutable de
  Windows, que no probé; la alternativa es un planificador sobre el dominio de bloques, comparando
  que el plan sea válido y no que sea el mismo, porque hay más de uno.
- **Niveles.** 1: el mundo, las acciones con sus precondiciones y efectos, y el estado del diálogo
  como proposiciones. 2: no hay formato de vuelta, salvo la exportación lógica que pide el manifiesto
  (`C20`); se propone `inapplicable` mientras no exista. 3: por estado de sesión y por plan válido,
  no por prosa: el manifiesto excluye la equivalencia textual del REPL (`X04`) y difiere el diálogo
  completo (`C18`).
- **Hoy en kimun.** Nada de diálogo ni de planificación; `C18` figura ausente y `C10` (`retract`,
  `why`) también.
- **Qué falta al núcleo:** buscar sobre estados hipotéticos encadenados (un `with` sobre otro), con
  vuelta atrás; la acción como transacción cuya causa es la meta, para que `why` sea una consulta
  sobre `history` (B1, B2, E5); el estado del discurso como datos; la respuesta «ambiguo, con
  candidatos» (capa G); y retractar manteniendo las otras pruebas de un hecho (G4).
- **Depende de:** L1, E5 y G4.

## 5. Orden

De lo más barato a lo más caro. El costo se estima por lo que hay que construir antes; no está medido.

| Orden | Caso | Por qué ahí | Nodos previos |
|---|---|---|---|
| 1 | RDF, niveles 1 y 2 | traductor y oráculo existen; falta el test de vuelta | L1 |
| 2 | SKOS, niveles 1 y 2 | igual; el vocabulario está compilado | L1 |
| 3 | SPARQL, nivel 3 sobre lo que Datalog ya admite | los dos lados existen; mide antes de decidir E4 | L1 |
| 4 | SKOS, nivel 3 | la primera regla de vocabulario en el motor | E2 |
| 5 | SHACL, nivel 3 | formas a consultas; las piezas (`count`, `not`) están | E3 |
| 6 | OWL RL, nivel 3 | reglas a punto fijo, más listas e igualdad | E3 |
| 7 | SPARQL completo | unión opcional, caminos, multiconjuntos | E4 |
| 8 | SCXML | transición como transacción, y un oráculo que instalar | E5 (C1, B1) |
| 9 | Prolog (a), luego (b) | (a) es Datalog; (b) pide términos compuestos | E2; E6 |
| 10 | ELIZA | secuencias, plantillas y estado por turno | E6, E5 |
| 11 | Lisp | evaluación con entornos y recursión sin cota | E6, D1, D4 |
| 12 | SHRDLU (a), luego (b) | necesita casi todo lo anterior | E5, G4 |

Entre ELIZA y Lisp el orden es una estimación: los dos dependen de E6 y ninguno tiene nada hecho.
El nivel 1 de los diez se puede escribir apenas exista L1, sin esperar a la fase E (§7, decisión 6).

## 6. Operaciones que faltan, juntas

Cada fila es una operación o una propiedad que algún caso necesita y que no encontré en el núcleo
de hoy. La columna de nodo dice dónde ya está en el plan; «sin nodo» es lo que la batería agrega.

| Falta | La piden | Nodo del plan |
|---|---|---|
| Reglas guardadas como proposiciones y llevadas a punto fijo por el motor | SKOS, OWL RL, SHACL (caminos), Prolog | E2, E6 |
| Cada deducción con sus premisas y su regla | OWL RL, Prolog, SHRDLU (`why`) | G4 |
| Validar o evaluar sobre el valor hipotético (`with`) | SHACL, SCXML (guarda), SPARQL (`CONSTRUCT`) | C1 |
| Una transición o una acción como transacción con PROV, y la traza leída con `history` | SCXML, ELIZA, SHRDLU | E5, B1, B2 |
| Contexto y relación como entidades, con jerarquía de contextos | RDF (grafo nombrado), Lisp (entorno), SHRDLU (foco) | D1, D4 |
| Desconocido distinto de falso; mundo abierto y mundo cerrado en el mismo grafo | OWL RL frente a SHACL y a Prolog | G2, G3 |
| Unión opcional (valor por defecto para lo que no liga) y respuestas como multiconjunto | SPARQL | sin nodo (cae en E4) |
| Recorrer una secuencia ordenada dentro de una consulta: listas, caminos de cero o más pasos | SHACL, OWL RL (`rdf:List`), SPARQL, ELIZA, Lisp | sin nodo |
| Términos compuestos con variables, y unificación sobre la estructura | Prolog (b), Lisp, ELIZA | sin nodo (el manifiesto lo tiene como `C08` y `C25`) |
| Crear términos o entidades durante la evaluación, con cota de costo declarada | Prolog (b), Lisp | sin nodo |
| Casar un patrón con segmentos de largo variable e instanciar una plantilla | ELIZA | sin nodo |
| Secuencia de soluciones en orden (no solo el conjunto) | Prolog, ELIZA | sin nodo |
| Búsqueda con vuelta atrás sobre estados hipotéticos encadenados | SHRDLU (b) | sin nodo |
| Igualdad entre identidades (`owl/sameAs`) | OWL RL | sin nodo (roza D5) |
| Emitir y leer el formato del oráculo: XML de SCXML, cláusulas de Prolog, S-expresiones | SCXML, Prolog, Lisp | sin nodo |

## 7. Decisiones para JP

1. **Qué motor es el que «ejecuta» en el nivel 3.** (a) Datalog sobre Datomic, en kimun, que es lo
   que supone este borrador; (b) el motor matricial de wittgenstein; (c) los dos, y deben coincidir.
   La frase «Lisp vectorial» apunta a (b) o (c); el alcance de esta tarea deja el motor matricial fuera.
2. **Dónde viven los casos.** (a) En kimun, como fixtures; (b) en wittgenstein; (c) en el contrato
   compartido del nodo W1, para que los dos motores lean los mismos casos. El manifiesto
   (`docs/v2/tests/wittgenstein-manifest.md`) ya tiene fixtures que se cruzan con SHRDLU (`F-W08`) y
   con Prolog (`F-W05`).
3. **Qué oráculos se instalan.** SCXML: Apache Commons SCXML (JVM), SCION (JavaScript) u otro. Prolog:
   SWI-Prolog, Scryer o Trealla. ELIZA: una reimplementación que reproduzca el diálogo de 1966, o
   quedarse con el diálogo publicado como único oráculo. No comprobé ninguna de estas opciones.
4. **SHRDLU: solo el diálogo, o también los bloques.** El spec de wittgenstein descarta a propósito
   el planificador y el mundo de bloques; la conversación de origen lo nombra como «planificación y
   acción». Si entran los bloques, hay que elegir su oráculo.
5. **Hasta dónde llega cada formalismo.** (a) Solo el caso mínimo; (b) el caso mínimo y después la
   suite oficial donde existe (SPARQL 1.1, `data-shapes` de SHACL, IRP de SCXML, los casos de OWL 2),
   informando el porcentaje que pasa.
6. **Por niveles o por formalismo.** (a) El nivel 1 de los diez primero, que no depende de la fase E
   y dice pronto qué no se puede ni escribir; (b) formalismo por formalismo, como está el plan (L2 a L9).
7. **OWL sale de «diferido».** El manifiesto difiere los importadores OWL por no tener consumidor
   (`C28`). Si la batería es ese consumidor, la fila cambia; si no, el caso de OWL RL se limita a lo
   que ya importa el compilador de vocabularios.
8. **Qué se hace con lo que no sale.** (a) Se registra como resultado y la batería mide, sin
   obligación de cubrirlo (el corte de Prolog, `<script>` de SCXML); (b) cada falta abre una tarea.
   Este borrador propone (a) para lo que el formalismo define de forma no declarativa.
9. **El plan dice que L4 depende de E4.** La parte de SPARQL que Datalog ya admite se puede medir
   antes (§4.3). ¿Se parte L4 en dos o se deja como está?

## 8. Lo que este borrador no comprobó

- No corrió ningún test, ningún oráculo ni ninguna JVM: el estado «hoy» es lectura de código y de
  nombres de test.
- Los resultados esperados de los casos mínimos salen de la definición de cada formalismo, no de
  ejecutar su implementación.
- Lo que «no encontré» se buscó con `grep` sobre `components`, `bases`, `kimun` y `adapters`; puede
  existir con otro nombre.
- El diálogo de ELIZA se cita de memoria de la publicación; el caso escrito debe tomarlo de la fuente.
