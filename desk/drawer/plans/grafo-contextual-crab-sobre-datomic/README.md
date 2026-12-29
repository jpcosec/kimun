# El grafo contextual (CRAB) sobre Datomic: plan

Borrador del 2026-12-28, pedido por JP. Todavía no son tareas: cada nodo se escribe como tarea
cuando le toca (`deskops add task --from-drawer`).

## De dónde sale

- La conversación de JP sobre Datomic, CRAB y lenguajes formales (2026-12-28):
  `runs/research/2026-12-28-crab-datomic/conversacion-chatgpt.md`. No es autoridad: el asistente de
  esa conversación leyó el código sin correrlo.
- La propuesta de JP: `kimun-spec-grafo-contextual.md`.
- Cómo usa kimun Datomic hoy, con `ruta:línea`: `runs/research/2026-12-28-crab-datomic/uso-actual-de-datomic.md`.
- MilaDB quedó descartado como motor por ahora (`docs/v2/drafts/evaluacion-miladb.md`, en la rama
  `deskops/deskops-e-72afd53bf471`). El motor sigue siendo Datomic Local.

## El problema

Datomic Local es hoy un respaldo en disco del grafo de mapas. Las consultas corren sobre una copia
en memoria, la historia no se lee, `with` no se usa, la relación y el contexto son strings y la
procedencia va en EDN opaco. Las ideas de la conversación suponen lo contrario: que la base
publicada es el grafo.

## Nodos

Estado: **lista** (se puede escribir como tarea), **diseño** (necesita antes el borrador de su
fase) o **decisión** (necesita una respuesta de JP).

### A. La base publicada es el grafo

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| A0 | Borrador de diseño de las fases A a D, medido sobre este repo: esquema, orden de cortes, costos | — | lista |
| A1 | `d-q` y `pull` leen la base publicada, con refs nativas; se va la vista `:mem` reconstruida | A0 | diseño |
| A2 | Los lectores del mapa (`:propositions`) pasan a consultar, un lector por tarea | A1 | diseño |
| A3 | La cabeza esperada se comprueba dentro de la transacción, y una publicación se ve entera o no se ve | A0 | diseño |
| A4 | Una proposición quitada no deja una entidad a medias | A1 | diseño |
| A5 | Las seis operaciones (`q`, `pull`, `with`, `transact`, `as-of`, `history`) son la superficie del núcleo, y los evaluadores se escriben sobre ellas | A1 | diseño |

Cruza con tareas abiertas: «los comandos que solo leen usan la sesión abierta» y «un valor que no
se puede volver a leer se rechaza» tocan `project-session` y `datom-mapping`.

### B. El tiempo se consulta

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| B1 | La transacción de una publicación dice quién, por qué y con qué lote, con PROV, y se puede consultar | A0 | diseño |
| B2 | «Qué cambió» entre dos publicaciones: altas y bajas de proposiciones y anchorings, con su causa | B1 | diseño |
| B3 | Consultar «como estaba en la publicación t» desde la CLI y el SDK | A1 | diseño |
| B4 | La historia no se pierde cuando la base se rehace desde los archivos | A0 | decisión: ¿la base es derivada (se puede botar) o guarda historia que no está en ningún otro lado? |
| B5 | Lo calculado y lo efímero no acumulan historia (`:db/noHistory` o base aparte) | A0 | diseño |
| B6 | La historia de la valoración de un hecho: qué sostenía kimun en cada publicación y por qué cambió | B2, G2 | diseño |

### C. Especulación

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| C1 | Un cambio se valida sobre el valor hipotético (`with`): hooks, formas y reglas corren ahí, y recién entonces se publica | A1, A3 | diseño |
| C2 | `what-if` usa `with` en vez de copiar mapas | C1 | diseño |

### D. El esquema dice CRAB

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| D1 | La relación y el contexto son entidades (refs), y se puede predicar sobre ellas | A0 | diseño |
| D2 | La firma de una relación (tipos de sus argumentos, contextos donde vale) es dato del esquema | D1 | diseño |
| D3 | RAB separado de CRAB, como pide la propuesta | D1 | decisión: hoy el id es `digest {:r :a :b :context}`; separar cambia todos los ids |
| D4 | La jerarquía de contextos y sus reglas de transporte son datos; ninguna inferencia cruza contextos sin una regla que lo autorice | D1 | diseño |
| D9 | Una regla de un contexto se evalúa sobre los hechos de ese contexto: hoy el contexto solo elige qué reglas corren y los hechos son los de todos los contextos juntos, así que la regla de modo único de QA sale rota por lo que dice Producción (`docs/v2/tests/agente-nuevo/resultado-base.md`, pregunta 8) | D1, D4 | replantear (JP, 2026-12-29) |
| D5 | Las alineaciones entre términos (`skos:exactMatch`, puentes) se consultan en el motor | D1 | diseño |
| D6 | `:why`, `:fingerprint`, las fuentes y las actividades salen del EDN opaco y se consultan | A0 | diseño |
| D7 | Fuente, revisión y ocurrencia como entidades; el anchoring apunta a una ocurrencia (Web Annotation) | D6 | diseño |
| D8 | El árbol estructural (Merkle) de cada revisión se guarda y se comparte entre revisiones | D7 | decisión: dónde vive el árbol (la propuesta dice «almacén de árboles versionados») |

### G. Sentido y verdad (capa G)

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| G1 | Spec de la capa G sobre sentido × verdad, leyendo wittgenstein y la propuesta del grafo contextual (`desk/drawer/tasks/task-g1-…`) | — | lista; el spec lo aprueba JP |
| G2 | Sentido (`sinnvoll`, `sinnlos`, `unsinnig`) y verdad (anclado, derivado) como datos; se va `:proposed` | G1 | decisión: la aprobación de G1 |
| G3 | Retirado, desconocido y falso se distinguen; retractar no dice «falso» | G2 | decisión |
| G4 | Composición: premisas → conclusión con la regla usada; varias justificaciones por hecho | G2, D1 | decisión |
| G5 | Corridas de verificador con su alcance y su resultado (EARL); pasar una forma certifica esa forma, no el hecho | G2, D7 | decisión |
| G6 | Contradicción: una regla que hace incompatibles dos afirmaciones en un contexto | G4 | decisión |

JP (2026-12-28): la decisión J1 del spec G1 («verdad = anclado o derivado») **no se cierra**. En
wittgenstein (`wiki/representacion-semantica.md`, versión final del 2026-12-22, y artículos 03, 12 y
23) el valor de verdad es verdadero, falso o desconocido, relativo al contexto, las reglas y la
evidencia; anclado y derivado son cómo se respalda ese valor, no el valor. Ningún nodo de las fases
A a E puede fijar en el esquema una de las dos lecturas: guarda anchorings, composiciones y
corridas, y deja el valor de verdad como algo que se calcula encima.

### Corrección de JP sobre el contexto (2026-12-29)

Al revisar `runs/research/2026-12-28-crab-datomic/decision-reglas-por-contexto.md`, JP contestó que
el planteo de D9 («qué hechos ve una regla», «un contexto ve a otro», «adopta sus reglas») está
entendido al revés. Lo que dijo, resumido sin cambiarle el sentido:

- Hay **un solo grafo**, y tiene que ser siempre coherente: no admite contradicciones ni
  proposiciones *unsinnig*.
- Eso no significa que haya conocimiento que no se pueda agregar: lo que choca **se resuelve**.
- Si algo contradice a algo, lo más probable es que sea así en una localidad y distinto en otra
  (una app con una base local y otra desplegada en la nube). **Ahí entra el contexto**: una cosa no
  es cierta a secas, es cierta según el contexto en que se está hablando.
- El contexto no es una restricción: es una **taxonomía de discursos**. Un ADR vale cuando se habla
  de UI y no en backend; una regla vale en un momento y queda deprecada en otro.
- Los contextos son **tan contexteables como cualquier hecho**.
- Un hecho puede responder a una **transversalidad de contextos**: una vista de una UI habla a la
  vez de cierta API, cierta regla de negocio, cierta decisión de método y cierta forma de despliegue.

Ya estaba escrito y no lo leí al plantear D9: `docs/v2/00-nucleo.md` 4.4, y
`docs/v2/14-juego-del-lenguaje.md` P4 (§1), «Consecuencia de P4» (§3) y el conflicto lógico (§6):
lo produce el evaluador al detectar incompatibilidad dentro de un contexto, vive fuera de lo
afirmado hasta que un actor lo resuelve, y se resuelve separando en contextos distintos o
retractando con historia.

Consecuencias para el plan:

- `docs/v2/drafts/diseno-reglas-por-contexto.md` mide bien el defecto (kimun juzga mezclando los
  contextos) pero sus opciones (a, b1, b2, c) parten de la visibilidad entre contextos, que no es el
  modelo. Sus medidas sirven; su recomendación no.
- D9 se replantea: la coherencia se juzga dentro de cada contexto; un choque no es una violación que
  se informa y ya, es un conflicto que pide resolverse (separar por contexto, o corregir).
- D3 (un hecho en varios contextos) y D4 (cómo se relacionan los contextos) dejan de ser «jerarquía
  y transporte»: son la taxonomía de discursos y la transversalidad, con el contexto como término
  del que también se predica (D1 ya lo dejó como entidad).

### Segunda precisión de JP sobre el contexto (2026-12-29)

Después de leer `docs/v2/drafts/diseno-coherencia-por-contexto.md` §0 y sus cinco preguntas, JP
precisó (resumido sin cambiarle el sentido):

- **Qué es un contexto:** «propiedades compartidas sobre una serie de hechos». No es solo de qué se
  habla (la UI de una app, de varias, de una librería, de una parte): es también **cómo se dice**:
  el canal, el lenguaje (formal o libre, español, SKOS, RDF, un estándar del W3C), la ontología
  general, etc.
- **La taxonomía** funciona como «este hecho vale en tales partes, **excepto** en esta subparte,
  donde hay otra regla».
- **Al escribir un hecho, lo ideal es que ya venga indexando sus contextos** (habla de UI, está
  mencionado en tal documento, es pregunta directa a un cliente). No todo sale de las colisiones;
  pero si algo colisiona, lo probable es que falte revisar los contextos de esos hechos.
- **La fecha indexa contextos:** esta regla está deprecada, valió mientras usábamos tal librería,
  vale hasta tal fecha, fue sobreescrita por esta otra.
- **Pregunta 1 (¿una regla es una cosa dicha más?):** de base todo hecho tiene el mismo nivel de
  validez: una regla, el resultado de un script, un documento leído, una decisión humana, la
  propuesta de un modelo. **Cada ontología, la de cada base de conocimiento, declara las jerarquías
  que permiten resolver los choques.** No hay un sistema de reglas universal ni se puede predecir
  cada choque; lo que se deja es una **metodología**, abierta a crítica, reimplementación y prueba.
- **Pregunta 2 (¿lo general vale en lo fino?):** depende del caso. Si lo general dice «no dejamos
  cosas hardcodeadas», una cosa hardcodeada en un caso chico es una violación de una regla
  absoluta, no una excepción. El sistema tiene que permitir esa sutileza.
- **Pregunta 3 (¿con qué se dice la taxonomía?):** un contexto no es puro: siempre toca varios
  dominios, y no siempre se tiene claro al escribir. Por eso importan tanto las fuentes y saber
  cuándo y quién dice cada cosa.
- **Pregunta 4 (cómo se guarda un hecho en varios contextos):** es decisión de implementación, no
  de JP.
- **Pregunta 5 (`doctor`):** está mal planteado. Una cosa es diagnosticar la instalación y otra
  diagnosticar la estructura y la integridad de la base de conocimiento. Hay que replantear qué es
  y cómo funciona.

Consecuencias:

- Un contexto deja de ser un nombre único por hecho: es un conjunto de propiedades, y un hecho
  indexa varias. Para guardarlo se toma la opción que no cambia identificadores (la forma con
  identificador propio y «se dice en» al lado).
- «Qué vale en un discurso» no es una regla fija de kimun: lo general vale en lo fino salvo
  excepción declarada, y si una regla es absoluta o admite excepciones lo declara la ontología de
  la base, igual que qué tipo de fuente pesa más al resolver un choque.
- `doctor` se parte: instalación por un lado, base de conocimiento por otro.

### Respuestas de JP al diseño del contexto como propiedades (2026-12-29)

JP revisó la primera página de `docs/v2/drafts/diseno-contexto-como-propiedades.md` y no la corrigió.
Contestó sus cinco preguntas (§7):

1. **Si la ontología no dice nada sobre un choque:** «la ontología debe declararlo». El choque queda
   pendiente y lo que falta es una declaración de la base; kimun no elige por defecto.
2. **Una regla cuenta solo los hechos que comparten aquello de lo que habla:** sí.
3. **Entre qué se declara que algo pesa más:** «entre todo». Sin restricción a tipos de fuente o
   canales.
4. **Cuándo se dijo un hecho:** siempre la publicación en que kimun lo vio. La fecha escrita a mano
   no es el «cuándo».
5. **Un choque pendiente** sale con un código propio, distinto del de base ilegible y del de
   violación de una regla absoluta.

Con esto los cortes 2 a 5 de §8 de ese borrador dejan de esperar decisión. Del corte 2 se cae
«guardar la fecha escrita» (por la respuesta 4); «vale hasta» sigue siendo una fecha escrita, porque
es una propiedad del hecho y no su «cuándo».

### Respuestas de JP sobre las reglas de los paquetes (2026-12-29)

El corte 4 (juzgar cada regla en su contexto) dejó a las reglas de un paquete (`work.flow`,
`wiki.core`, `sldb.onto`) sin contar los hechos de un proyecto, y a los guardas dejando pasar en
silencio. JP contestó:

1. **Instalar el paquete ya es la declaración.** El proyecto que lista un paquete dice con eso que
   las reglas del paquete valen sobre sus hechos; no hace falta una línea por contexto. La base
   puede declarar excepciones encima.
2. **Un guarda cuya regla no contó ningún hecho de los que habla rechaza y dice por qué.** Nunca
   deja pasar en silencio.

### E. Un motor, varios lenguajes

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| E1 | SHACL, SPARQL y OWL dejan de recibir el grafo entero como texto en cada llamada: una vista RDF por publicación | A1 | diseño |
| E2 | La jerarquía (`subclass*`) y las reglas de un vocabulario son reglas Datalog del motor | A1 | diseño |
| E3 | Qué parte de SHACL y de OWL RL se compila a Datalog, medida contra pyshacl y owlrl como oráculos | E2, L1 | diseño |
| E4 | SPARQL queda como interfaz de intercambio, no como consulta interna | E3 | diseño |
| E5 | Una máquina SCXML corre sobre la base: el estado son datoms y una transición es una transacción con su PROV | C1, B1 | diseño |
| E6 | Las reglas y las operaciones se escriben como proposiciones (código como datos) | E2, G4 | diseño |
| E7 | Los embeddings son un índice derivado, atado a identidad, contexto y versión del modelo, sin autoridad sobre los hechos | D1 | diseño; cruza con la tarea abierta de search y embeddings |

### L. Los lenguajes formales como batería de pruebas

La hipótesis de la conversación: OWL, SHACL, SHRDLU o ELIZA son pruebas de lo que CRAB puede
expresar y ejecutar; CRAB sería el lenguaje común, «una especie de Lisp vectorial». Tres niveles
por formalismo, que no se implican: **representa** (CRAB codifica sus estructuras), **conserva el
significado**, **ejecuta igual** (da los mismos resultados que su implementación de referencia).
Cada operación que no sale dice qué le falta al núcleo.

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| L1 | Borrador de la batería: por formalismo, qué capacidad prueba, el caso mínimo, el oráculo y cómo se mide cada nivel | — | lista |
| L2 | RDF y SKOS: ida y vuelta y taxonomías | L1 | diseño |
| L2a | RDF se representa y vuelve igual: `kimun languages` falla hoy los niveles 1 y 2 (el traductor solo escribe predicados declarados como propiedad, un mismo recurso es un término distinto por contexto y el nombre del grafo no vuelve). Tres formalismos chocan con lo mismo: RDF, OWL RL (niveles 1 y 2, `escribe` sin declarar pierde sus hechos) y cualquier grafo externo Diseño medido en `docs/v2/drafts/diseno-rdf-ida-y-vuelta.md`: tres defectos con causas distintas; espera sus decisiones (§10) | L2 | decisión de JP |
| L4a | SPARQL sobre el motor propio: falta la unión opcional (`get-else`) y contestar multiconjuntos (4 de 10 consultas fallan en `kimun languages`) | L2 | diseño |
| L3 | SHACL y OWL RL contra pyshacl y owlrl | L1, E3 | diseño |
| L4 | SPARQL: las consultas de aceptación dan lo mismo en Datalog | L1, E4 | diseño |
| L5 | SCXML: una máquina de ejemplo da la misma traza | L1, E5 | diseño |
| L6 | Prolog: unificación, recursión y resolución | L1, E2 | diseño |
| L7 | ELIZA: patrones y transformaciones simbólicas | L1, E6 | diseño |
| L8 | SHRDLU: contexto, planificación y acción (hay spec en wittgenstein, `matrix-shrdlu-spec`) | L1, E5, G4 | diseño |
| L9 | Lisp: composición, evaluación y código como datos | L1, E6 | diseño |

### W. El borde con wittgenstein

Fuera de este repo salvo el contrato. La conversación propone unificar el contrato de datos CRAB
entre los dos proyectos, no fusionarlos.

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| W1 | El contrato CRAB compartido (identidades, contexto, sentido, verdad, evidencia) escrito una vez | G1, D1 | decisión de JP: en qué repo vive |
| W2 | Compilador de mundos locales: de la base a las matrices de un juego (`W_i`), como vista regenerable | W1, D2, D4 | decisión |
| W3 | Lo que el motor matricial concluye vuelve como hechos derivados, con las premisas y la regla que lo justifican | W2, G4 | decisión |

### Z. La prueba final

JP (2026-12-28): la prueba final es que un agente nuevo, sin contexto, lo use satisfactoriamente.
El agente recibe solo el paquete de `bb release` sobre un proyecto de ejemplo y lo que kimun dice
de sí mismo (`--help`, el catálogo del SDK, la documentación que el paquete trae). No recibe este
plan, los borradores ni la conversación. Si no lo logra, la falla es de kimun (falta la operación,
o la superficie no la explica), y se arregla ahí, no en el encargo del agente.

| # | Nodo | Depende de | Estado |
|---|---|---|---|
| Z0 | El proyecto de ejemplo y las preguntas, con su respuesta esperada: el caso base de la propuesta (README y configuración que dicen OAuth, la configuración pasa a SAML) | A0 | diseño |
| Z1 | Corte de lectura y tiempo: el agente responde «qué dice esta fuente», «qué cambió entre estas dos publicaciones» y «cómo estaba en la publicación t» | A1, B2, B3, Z0 | diseño |
| Z2 | Corte de especulación: el agente comprueba un cambio sin escribirlo y dice qué regla lo rechaza | C1, Z0 | diseño |
| Z3 | Corte de respaldo: el agente responde «por qué sostiene kimun este hecho» hasta la fuente | G4, G5, Z0 | decisión (capa G) |
| Z4 | Corte de lenguajes: el agente corre la batería y lee qué pasa y qué falta | L2, Z0 | diseño |
| Z5 | Lo que kimun dice de sí mismo alcanza: validar, certeza, exportar y `what-if` se descubren desde `--help`, no solo desde un catálogo dentro de `eval` (`resultado-base.md`, «descubribilidad») | Z0 | diseño |

Cada corte de código cierra con su Z: una corrida del agente nuevo guardada en `runs/`, con las
preguntas, lo que respondió y lo que usó.

## Orden

1. A0, G1 y L1 en paralelo: son borradores y no tocan código.
2. Con A0: A1, A3 y B1; después A2, B2, B3, C1 y D1.
3. Con G1 aprobado: G2 en adelante.
4. Con L1: L2, y el resto de la batería a medida que E avanza.
5. Cada corte de código (A1 en adelante) se da por hecho cuando pasa su prueba Z.
