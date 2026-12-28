# Kimun · Especificación del grafo contextual y su núcleo de datos

**Propuesta para implementar · 20 de diciembre de 2026**

## 1. Resultado esperado

Kimun observa fuentes versionadas, publica un grafo de proposiciones contextualizadas y permite seguir el recorrido desde una afirmación hasta el texto, la regla o la verificación que la sustenta. Cuando cambia una fuente, Kimun identifica qué parte de ese recorrido debe reevaluarse.

El producto debe responder tres preguntas usando la misma vista del grafo.

| Pregunta | Resultado |
|---|---|
| **¿Qué dice esta fuente?** | Anchorings de una revisión, con fragmento, proposición y contexto. |
| **¿Por qué sostiene Kimun este hecho?** | Justificaciones, premisas y verificaciones vigentes. Cada camino llega a una fuente y revisión, o a un axioma o decisión explícitos. |
| **¿Qué cambió?** | Cambios de evidencia, respaldo y verificación entre dos publicaciones del grafo. Cada cambio identifica su causa. |

El primer corte cubre un repositorio Git, un conjunto pequeño de declaraciones Clojure, un documento Markdown, una fuente estructurada y un verificador determinista. Git es un proveedor de revisiones. Las demás fuentes y ontologías se integran a través de adaptadores. El almacenamiento y las consultas del grafo publicado quedan a cargo de un solo motor por despliegue.

## 2. Contrato del modelo

### Proposición y contexto

**RAB** es la proposición $(R, A, B)$ que RDF ordena como $(A, R, B)$, sujeto, predicado y objeto. Kimun le asigna identidad cuando necesita citarla, compartirla entre contextos o usarla como argumento de otra proposición. Los recursos conservan su IRI. Los literales conservan valor léxico, datatype o etiqueta de idioma según corresponda. Los nodos en blanco de una importación se identifican dentro de su fuente y ámbito de importación. [RDF 1.1 Concepts](https://www.w3.org/TR/rdf11-concepts/).

**CRAB** es la combinación de un RAB y un contexto explícito. Tiene identidad propia. Dos CRAB pueden compartir tripleta y tener respaldos o verificaciones distintos. La igualdad de etiquetas y la similitud semántica pueden proponer una alineación. La identidad y el transporte entre vocabularios requieren una correspondencia explícita.

**Contexto** identifica un ámbito semántico, como una API en QA según un vocabulario de despliegue. Cada evaluación fija la revisión de la ontología y de las reglas aplicables. Un cambio de versión de esas reglas puede reevaluar el mismo CRAB. Un cambio de ámbito, como mover una afirmación de QA a Producción, genera otro CRAB. Los contextos pueden tener jerarquías, con reglas de transporte explícitas.

**Índice semántico** es una vista regenerable para recuperar términos, hechos o anchorings relevantes. Puede combinar relaciones explícitas, búsqueda textual y similitud. Cada pertenencia que afecte una conclusión tiene que poder explicarse por un anchoring, una regla o una decisión registrada.

### Entidades y vínculos

| Entidad | Datos durables | Identidad o cardinalidad |
|---|---|---|
| **Término** | ID, clase, IRI o representación de literal. Una relación puede declarar tipos de argumentos y contextos aplicables. | ID propio. Las etiquetas se pueden editar sin reasignar identidad. |
| **RAB** | Referencias a sujeto $A$, relación $R$ y objeto $B$. | Una identidad por tripleta de IDs ordenada. Es inmutable. |
| **Contexto** | ID de ámbito y referencia a una política versionada de vocabularios, restricciones y transporte. | ID estable para el ámbito. Cada publicación fija las versiones usadas. |
| **CRAB** | Referencia al RAB y al contexto. | Una identidad por par $(RAB, C)$. Es inmutable. |
| **Fuente y revisión** | ID de fuente, ruta o URI, referencia recuperable al original, raíz del árbol estructural y versión del lector. Para Git se registra el repositorio, el commit y el blob cuando corresponde. | La fuente puede cambiar de ruta. Una revisión publicada identifica tanto el original como el árbol que Kimun produjo al leerlo. |
| **Ancla y ocurrencia** | El ancla identifica una unidad a través de revisiones. La ocurrencia fija revisión, selector estructural, rango si está disponible y cita o huella verificable. | Un ancla puede tener varias ocurrencias históricas. La correspondencia ambigua queda pendiente de resolución. |
| **Anchoring** | Afirmación de la forma «esta ocurrencia dice este CRAB», con el contexto de lectura y sus dependencias estructurales. | ID propio y consultable. Varios anchorings pueden referir al mismo CRAB. |
| **Composición** | CRAB de salida, conjunto de premisas, versión de la regla o interpretación y, si corresponde, testigos de aplicación. | Cada grupo de premisas tiene identidad propia. Las premisas pueden referenciar anchorings o hechos de nivel superior. |
| **Verificador y corrida** | Contrato versionado, alcance, vista de entrada, revisiones inspeccionadas, resultado y evidencia. Una corrida identifica el CRAB o la restricción que evalúa. | Se conserva cada corrida. La vigencia se determina con sus entradas y alcance. |
| **Alineación** | Términos o contextos conectados, clase de correspondencia, dirección, ámbito y respaldo. | Se registra por separado de la identidad de los términos. |
| **Publicación del grafo** | Proyecto y rama o espacio de trabajo, cursor y revisiones de las fuentes, versiones de reglas y adaptadores, base de partida, transacción publicada e ID de lote. | Una cabeza por proyecto y rama. Cada publicación aceptada es identificable e idempotente. |

Un anchoring es una proposición de nivel superior. Su forma lógica es dice(ocurrencia, CRAB) bajo un contexto de lectura. En el almacenamiento, la entidad **Anchoring** puede ser la representación única de esa proposición, con la relación dice implícita en su clase. El modelo público la expone como proposición y permite usarla como premisa. Un extractor puede registrar, por ejemplo, que un README afirma «la API usa OAuth en QA». La conformidad de la implementación se observa mediante un verificador con su propia evidencia.

Una composición puede expresar «los anchorings 1, 3 y 5, tomados en conjunto, sustentan Q». Cada grupo requiere todas sus premisas. Si existe otro grupo suficiente, como [8, 9], se registra como una justificación adicional. Si se pierde una premisa, cae ese grupo y se conservan los demás respaldos vigentes. El primer corte evalúa dependencias acíclicas. Cualquier cierre recursivo posterior debe tener una semántica explícita y una raíz de soporte externa al ciclo.

### Estado y verdad

Kimun publica por separado el **origen** y el **resultado** de una afirmación. Una proposición puede estar afirmada por una fuente, justificada por una regla y evaluada por un test. Se pueden consultar los tres registros aunque discrepen.

| Dimensión | Valores o criterio |
|---|---|
| **Respaldo** | Con respaldo vigente, sin respaldo vigente o pendiente de reevaluación. La falta de respaldo deja el hecho indeterminado dentro de ese alcance. |
| **Verificación** | Pasa, falla, indeterminado o error de ejecución. Una corrida vencida conserva su resultado histórico. |
| **Ámbito del resultado** | Vista y revisiones efectivamente inspeccionadas, versión del verificador y cobertura que presta. Un test que pasa certifica la propiedad concreta definida por su contrato. |
| **Contradicción** | Requiere una regla que haga incompatibles las afirmaciones dentro del mismo contexto. Una negación explícita se representa como una proposición, junto con su respaldo. |

Ejemplo de contrato verificable. El perfil de arquitectura versionado puede definir «el módulo de dominio carece de dependencias sobre adaptadores HTTP». Un analizador observa todos los archivos del módulo. Kimun puede conservar el veredicto de esa regla como evidencia para un perfil más amplio de Clean Code, con la composición que declare cómo se agregan sus reglas.

## 3. Mutaciones e historial

### Qué se versiona y dónde vive

| Lugar | Qué guarda | Qué versión permite recuperar |
|---|---|---|
| **Git** | Archivos editados por personas cuando el repo es su fuente de trabajo. También las declaraciones Clojure, vocabularios Turtle, shapes SHACL y código de verificadores que se mantengan ahí. | El contenido exacto de un commit, incluidos los insumos de lectura y verificación que residan en el repo. |
| **Proveedor externo o almacén de snapshots** | La revisión original de cada fuente externa. Si el proveedor permite recuperarla con una referencia inmutable y durable, se guarda esa referencia. Si solo expone el estado actual, se conserva un snapshot del original. | Los bytes de la revisión que Kimun observó, incluidos detalles que el árbol estructural pueda omitir. |
| **Almacén de árboles versionados** | El árbol estructural completo de cada documento observado. Se guarda una raíz por versión y se comparten los subárboles idénticos entre revisiones. | Qué estructura leyó Kimun en cada revisión, incluidas partes que jamás se anclaron. Los nodos alcanzables desde una raíz histórica son datos durables. |
| **Datomic o motor equivalente** | Referencias a las revisiones originales y sus raíces, publicaciones, anchorings, RAB, CRAB, composiciones y corridas de verificación. | Qué observó, interpretó, publicó o verificó Kimun en una transacción y con qué evidencia. |
| **Caché** | Árbol de trabajo de Tree-sitter, índices semánticos, embeddings, índices inversos derivados para resolver dependencias y vistas RDF o Turtle generadas. | Estas vistas se reconstruyen desde las revisiones, vínculos y configuraciones durables. La evidencia de una publicación debe poder consultarse tras vaciar la caché. |

**A Git entra lo que se mantiene como fuente o regla.** El árbol versionado y Datomic guardan el historial automático de observación de Kimun. Una declaración editada y su proposición publicada se vinculan por procedencia. Así se puede recuperar tanto lo que se escribió como la interpretación que usó Kimun.

### Merkle y granularidad

La raíz Merkle identifica la estructura de una revisión bajo un contrato de lectura. Comparar dos raíces y sus nodos permite saltar las ramas con la misma huella. Ante una edición localizada, se guardan la parte cambiada y los ancestros que cambian hasta la raíz. El resto de los subárboles se comparte. La continuidad de un ancla se registra con su identidad y la resolución de sus ocurrencias. La huella identifica contenido y ayuda a localizar cambios.

El historial estructural cubre **todo documento observado**. La reevaluación alcanza **los hechos cuyas dependencias cambiaron**. Editar un párrafo ajeno publica una raíz nueva sin volver a verificar el resto. Editar el encabezado QA puede cambiar el contexto de una fila intacta y obliga a revisar el CRAB que depende de él. Los vínculos de dependencia que sustentan esa decisión se conservan en el grafo. Sus índices de búsqueda se pueden regenerar.

### Flujo de publicación

La referencia de fuente identifica qué revisión se leyó. La transacción del motor identifica cuándo Kimun la publicó. Ambas quedan enlazadas con la raíz estructural y la versión del lector. Eso permite distinguir «qué decía la fuente en la revisión X» de «qué había publicado Kimun al momento Y». El historial cubre las revisiones observadas por el sistema.

1. **Detectar y extraer.** Comparar el cursor anterior con la revisión nueva. Abrir fuentes afectadas, versionar su estructura y resolver las anclas pertinentes. Registrar la versión del extractor. Si el parser o el emparejamiento de anclas falla, conservar el último resultado publicado e indicar qué quedó pendiente.
2. **Comparar propuestas.** Hacer el diff por ancla y contexto. Si cambia la redacción y se conserva el CRAB, cambia la ocurrencia que lo sustenta. Si cambia el CRAB, se cierra la vigencia del anchoring anterior y se registra el nuevo. Una eliminación confirmada de la fuente o fragmento también puede cerrar un respaldo.
3. **Calcular impacto.** Seguir las referencias inversas desde ocurrencias, anchorings, premisas, reglas y alcances. Una tabla puede heredar su contexto de un encabezado. Un verificador puede depender de un patrón como **src/domain/**. Un encabezado editado o un archivo recién agregado activa las dependencias correspondientes aunque se mantengan intactos los fragmentos previos.
4. **Publicar.** Dejar recuperable el original y persistir los nodos nuevos del árbol antes de publicar sus referencias. En una transacción del grafo, registrar los nuevos datos, enlazar la revisión y la raíz, cerrar vigencias, marcar verificaciones afectadas como pendientes y avanzar la cabeza de publicación. Validar la cabeza esperada dentro del mismo commit mediante comparación atómica o serialización equivalente. Ante una carrera, recalcular contra la cabeza que ganó. Volver a enviar el mismo lote devuelve la publicación ya aceptada.
5. **Verificar.** Ejecutar analizadores, tests o formas SHACL contra la vista fijada por el trabajo. El trabajo pendiente queda durable o puede reconstruirse desde las invalidaciones publicadas. Escribir cada resultado junto con la publicación y revisiones que evaluó. Si llega tarde y sus dependencias ya cambiaron, queda disponible como evidencia histórica. La vista actual solo lo considera vigente si sus dependencias coinciden.

Las consultas de cambio comparan dos publicaciones del mismo proyecto y línea de revisión. Reportan altas y bajas de respaldo, cambios de contexto, invalidaciones y cambios de veredicto. Los índices y cachés se pueden borrar y reconstruir conservando el mismo resultado observable a partir de las entradas durables.

## 4. RDF, formatos y validadores

| Pieza | Función en Kimun |
|---|---|
| **RDF** | Forma de compartir términos, tripletas, vocabularios y entidades con identidad explícita. Un CRAB se puede exportar como recurso RDF con sujeto, relación, objeto y contexto. |
| **Turtle** | Sintaxis de importación y exportación para un grafo RDF. Al importar, una tripleta de dominio puede originar un anchoring a su declaración en la fuente. |
| **TriG** | Sintaxis para intercambiar varios grafos nombrados. Se puede exportar una vista por contexto o una vista de evidencia. La interpretación de cada grafo nombrado se declara en el perfil de intercambio. |
| **SHACL** | Verifica restricciones sobre una vista RDF concreta, como tipos, cardinalidades o estructura de una evidencia. Se registra qué versión de las shapes se usó y qué grafo se validó. |
| **SKOS, OWL, UML, Acme y otros** | Un paquete declara qué aspectos describe, qué entidades comparte con otros paquetes y qué adaptador o evaluador le corresponde. Los formatos de origen se conservan como revisiones de sus fuentes. |

El siguiente ejemplo exporta una proposición contextualizada y el anchoring que la referencia.

~~~turtle
@prefix k: <https://example.org/kimun/vocab#> .
@prefix ex: <https://example.org/project/> .

ex:claim-oauth-qa a k:ContextualClaim ;
    k:subject ex:api ;
    k:relation ex:authMode ;
    k:object ex:OAuth ;
    k:context ex:QA .

ex:readme-auth-r1 a k:Anchoring ;
    k:occurrence ex:readme-auth-occurrence-r1 ;
    k:asserts ex:claim-oauth-qa .
~~~

Ese grafo describe una afirmación de la fuente. Una vista de dominio puede proyectar la tripleta directa cuando su política de publicación la admite en el contexto correspondiente. La unión de grafos merece una política explícita, especialmente cuando una pregunta o una shape está acotada a un solo ambiente.

El primer corte reutiliza el adaptador semántico actual de Kimun para SHACL y SPARQL. El contrato del test registra la entrada y su resultado independientemente del proceso que lo ejecuta. [Adaptador RDF actual](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/adapters/semantic/kimun_semantic/ops.py#L368).

Referencias de formatos y validación. [Turtle](https://www.w3.org/TR/turtle/) · [TriG](https://www.w3.org/TR/trig/) · [SHACL](https://www.w3.org/TR/shacl/).

## 5. Núcleo de datos y decisión de motor

### Cambio respecto de Kimun actual

La revisión de **main** usada para este diseño muestra un grafo de mapas en memoria, un evaluador Datalog propio y un motor Datalevin con proyección compacta y persistencia auxiliar. Algunas escrituras aplican primero una mutación al grafo en memoria y luego sincronizan el motor. La consulta por patrón y la consulta Datalog tienen entradas separadas. También existe **db->pg-rows**, que genera filas para PostgreSQL y sirve como referencia de proyección.

El diseño propone converger a **un estado publicado por el motor y un camino de lectura desde ese estado**. Si una API necesita una forma de salida histórica de Kimun, el adaptador la deriva desde la misma vista del motor. Una vista materializada puede acelerar consultas si se regenera de forma reproducible. Todo estado derivado vive asociado a una revisión publicada.

| Permanece en Clojure | Se delega al motor |
|---|---|
| Interpretar declaraciones, adaptar formatos, adjudicar identidad de dominio y resolver anclas. | Guardar datoms, aplicar transacciones y resolver unicidad técnica y referencias. |
| Convertir operaciones de dominio a transacciones EDN y registrar procedencia. | Mantener índices, responder Datalog y pull, y abrir vistas históricas. |
| Evaluar reglas de Kimun, planificar invalidaciones y orquestar verificadores. | Publicar de forma atómica el estado y registrar las mutaciones durables. |

El arranque con el motor nuevo puede aprovechar el punto de inyección **EngineStore** y los tests de sesión existentes. El criterio para retirar duplicación llega cuando las operaciones de dominio emiten transacciones y las consultas públicas leen el motor. Cambiar solo la implementación de almacenamiento mantiene la doble ruta actual.

### Perfil portable Datomic / pg_mentat

El destino propuesto es **pg_mentat** sobre PostgreSQL, con **Datomic Local** como segunda implementación para comparar comportamiento. Cada instalación usa un backend canónico. Datomic Local embebe el motor en una JVM. Si Kimun entrega un binario Babashka, el proceso JVM es una decisión de empaquetado. pg_mentat se instala en PostgreSQL y tiene una interfaz SQL para transacciones EDN, consultas y pull. [Datomic Local](https://docs.datomic.com/operation/datomic-local.html) · [pg_mentat](https://pgxn.org/dist/pg_mentat/).

El contrato compartido parte con **transact, consulta Datalog, pull y vista por transacción**. Usa IDs de dominio string con identidad única, referencias, cardinalidad uno o muchas y tempids de texto. Las identidades de RAB y CRAB se derivan de sus componentes canónicos del dominio. Los IDs numéricos internos del motor quedan dentro del adaptador. En el primer corte las reglas ejecutables siguen en Clojure. La portabilidad de cada operación usada se comprueba con los mismos fixtures. El esquema compartido emplea IDs explícitos donde Datomic permite una tupla compuesta. [Compatibilidad documentada de pg_mentat](https://www.pgxn.org/dist/pg_mentat/1.21.1/docs/src/datomic-compat.html).

Fragmento de esquema EDN para la identidad y los vínculos de la afirmación contextualizada. El esquema completo también declara las entidades destino y los atributos de procedencia.

~~~clojure
[{:db/ident :claim/id
  :db/valueType :db.type/string
  :db/cardinality :db.cardinality/one
  :db/unique :db.unique/identity}
 {:db/ident :claim/rab
  :db/valueType :db.type/ref
  :db/cardinality :db.cardinality/one}
 {:db/ident :claim/context
  :db/valueType :db.type/ref
  :db/cardinality :db.cardinality/one}
 {:db/ident :anchoring/id
  :db/valueType :db.type/string
  :db/cardinality :db.cardinality/one
  :db/unique :db.unique/identity}
 {:db/ident :anchoring/claim
  :db/valueType :db.type/ref
  :db/cardinality :db.cardinality/one}
 {:db/ident :anchoring/active?
  :db/valueType :db.type/boolean
  :db/cardinality :db.cardinality/one}]
~~~

La siguiente consulta devuelve el conjunto de anchorings activos para un CRAB. Se ejecuta sobre la vista actual o sobre la vista de una publicación histórica. La evidencia de detalle se obtiene por ID mediante pull.

~~~clojure
[:find ?anchoring-id
 :in $ ?claim-id
 :where
 [?claim :claim/id ?claim-id]
 [?anchoring :anchoring/claim ?claim]
 [?anchoring :anchoring/active? true]
 [?anchoring :anchoring/id ?anchoring-id]]
~~~

Migrar de motor implica adaptar la conexión, probar las operaciones usadas y reimportar los datos. Una exportación portable incluye IDs de dominio, procedencia y versiones. Si se exige conservar la historia anterior al corte, el alcance de migración debe incluir exportar y reproducir sus transacciones en orden lógico o mantener esa historia consultable como archivo. Una carga del estado actual inicia su historia en la transacción de importación.

## 6. Primer corte y criterios de aceptación

**Caso base.** En QA, un README y una configuración declaran OAuth como modo de autenticación. Un verificador inspecciona la configuración. Luego la configuración pasa a SAML mientras el README conserva OAuth. El verificador debe observar SAML en la nueva revisión y Kimun debe reportar la discrepancia según la regla de modo único del contexto QA. La edición posterior del README cierra la discrepancia conservando las afirmaciones anteriores en sus respectivas vistas.

| Prueba | Resultado exigido |
|---|---|
| **Fuente → afirmaciones** | Desde cada revisión se llega a sus anchorings, selector y CRAB. La consulta puede enumerar todas las afirmaciones escritas en la documentación. |
| **Afirmación → justificación** | Una composición con tres premisas devuelve las tres y sus citas. Al retirar una premisa, sobrevive una justificación alternativa suficiente. |
| **Reformulación y movimiento** | Cambiar redacción o mover una sección conserva el CRAB cuando la interpretación coincide y deja una nueva ocurrencia verificable. Una coincidencia ambigua queda registrada como tal. |
| **Cambio de contexto** | Cambiar solo el encabezado QA a Producción invalida los anchorings afectados sin tocar el respaldo independiente de QA. |
| **Cambio de alcance** | Un archivo nuevo dentro del módulo activa su verificador. Cambiar una shape o regla activa las verificaciones que usan su versión anterior. |
| **Versión estructural e impacto** | Editar un párrafo sin dependencias deja dos raíces consultables, reutiliza los subárboles intactos y conserva las verificaciones vigentes. Editar el encabezado que da contexto a una celda activa la reevaluación aunque el valor de la celda se conserve. |
| **Fuente recuperable y caché reconstruible** | Una revisión externa se puede abrir con su referencia durable o su snapshot. Después de descartar la caché, se recuperan el original, el árbol histórico y las mismas relaciones de respaldo del grafo. |
| **Evidencia y tiempo** | La edición deja consultable la evidencia anterior mediante la vista histórica. Una corrida tardía queda asociada a la revisión que realmente inspeccionó. |
| **Idempotencia y concurrencia** | Reaplicar un lote produce el mismo estado. Dos publicaciones sobre la misma cabeza resuelven el avance sin perder cambios. |
| **Interoperabilidad** | La exportación Turtle incluye IDs, contexto y procedencia verificables. La misma vista y shapes versionadas reproducen el resultado de validación. |
| **Paridad de motores** | Los mismos datos EDN y consultas de aceptación producen los mismos resultados de dominio en pg_mentat y Datomic Local. Las comparaciones usan IDs de dominio y resultados lógicos. |

### Orden de implementación propuesto

1. Congelar los fixtures del caso base y las consultas de aceptación. Inventariar los consumidores de q, d-q, pull y las escrituras de sesión en Kimun.
2. Implementar el esquema mínimo y el flujo de publicación en pg_mentat. Ejecutar los mismos fixtures en Datomic Local con un adaptador separado.
3. Conectar las declaraciones y anchorings existentes al camino de transacciones nuevo. Publicar la procedencia y la verificación del caso base, y exponer las tres consultas del producto.
4. Migrar una base de ejemplo y comparar sus resultados con el camino actual. Retirar las rutas duplicadas del corte cuando pasen las pruebas de identidad, round-trip, invalidación e historial.

### Base revisada

La propuesta se apoya en una revisión estática de **jpcosec/kimun**, commit **057a5e6**. Los ejemplos concretan el contrato de diseño. La ejecución de los fixtures y la cobertura de la versión desplegada de pg_mentat quedan como criterios de aceptación de la implementación.

- [Motor de sesión y contrato EngineStore](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/components/session/src/kimun/session/engine.cljc#L34)
- [Flujo actual de consulta y escritura de sesión](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/components/session/src/kimun/session/session.cljc#L639)
- [Esquema y evaluador Datalog](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/components/query/src/kimun/query/datalog.cljc#L16)
- [Proyección relacional db->pg-rows](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/components/session/src/kimun/session/engine_mappings.cljc#L31)
- [Núcleo conceptual de Kimun](https://github.com/jpcosec/kimun/blob/057a5e6fe572b3dc7a23cc9a3b7228b422ba384a/docs/v2/00-nucleo.md)
