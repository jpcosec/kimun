# Decisiones pendientes para el dueño

> Lista del coordinador, abierta el 2026-11-30 por pedido del dueño («me dejas las decisiones
> pendientes para mañana»). Cada fila dice qué hay que decidir, qué propone el coordinador y dónde
> está el detalle. Mientras no se decida, nada de esto se implementa.

## Modelo semántico del grafo

> **Ratificada por el dueño el 2026-12-12: «dale».** Las filas 1 a 10 de la tabla de abajo, con las
> respuestas de los principios del dueño (2026-12-01), quedan **aprobadas**; la tabla se conserva
> como historia de las propuestas. Las filas 11 y 12 no entran en esa ratificación: la 11 está
> cumplida (2026-12-11, `40331019`) y la 12 ya no tiene objeto en el código (`kimun.legacy` no está
> bajo `src/`), con su sustancia semántica todavía en manos del dueño.

Detalle en:
- el diseño de kimun: `docs/v2/drafts/diseno-modelo-semantico-del-grafo.md` §7;
- el diseño de sldb: `~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modelo-semantico.md`;
- la comparación entre los dos: `~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/modelo-semantico-comparacion.md`.

El agente de sldb propone tomar el diseño de kimun como base.

| # | Qué decidir | Propuesta de kimun | Lo que dice sldb |
|---|---|---|---|
| 1 | Cómo se nombran los contextos de vocabulario | `vocab.<prefijo>`, con el prefijo convencional (`vocab.prov`, alias `prov`) | — |
| 2 | Autor de un vocabulario compilado | El autor del vocabulario (`"W3C PROV-O 2013"`), `:how :observed`, con origen «compilado por kimun desde <fuente> <sha256>» | — |
| 3 | Cuánto de OWL entra | RDFS y OWL RL como reglas Datalog (las cadenas de propiedades incluidas); sin razonador DL | Distingue cuánto *entiende* el kernel de cuánto solo *guarda* |
| 4 | `rdfs:domain` y `rdfs:range` | Deducen: dan un tipo calculado, sin autoridad | Comprueban y no deducen |
| 5 | `def-type` y la forma SHACL | Se funden: `def-type` pasa a ser una forma SHACL escrita en Clojure | Dos clases de forma con nombres distintos |
| 6 | Lector de RDF para compilar | Adaptador periférico en Python con rdflib (cubre Turtle y RDF/XML) | — |
| 7 | SPARQL | Cara traducida a Datalog; un solo lenguaje interno | — |
| 8 | Contra qué se proyecta un modelo de documento | Clase más forma SHACL (la forma dice qué campos son obligatorios) | — |
| 9 | Jev (TypeSafe) para proponer | Adaptador periférico detrás de un puerto; todo entra `:proposed`; requiere permiso por proyecto para mandar contenido afuera | Lo pone como primer productor de `:proposed`, en el paso de texto a término |

Ya decidido el 2026-11-30:
- **Literales tipados:** entran al kernel.
- **Nombres:** estándar, con la gramática en Clojure.
- **Vocabularios:** se dejan compilados de antemano.
- **Herencia por puntos:** es `rdfs:subClassOf`.
- **Ubicación:** el modelo va en el kernel y antes de los plugins.

## Kernel

| # | Qué decidir | Propuesta |
|---|---|---|
| 10 | `kimun.kernel.graph.types` mezcla el tipado con la convención de jerarquía por puntos | Con el modelo semántico, la jerarquía por puntos pasa a ser `rdfs:subClassOf` calculado y sale de `types`. Se decide junto con el punto 3. |
| 11 | Markdown tiene dos caminos de lectura (el parser propio `cst` y tree-sitter `cst_ast`), y además `blocks` | Unificar en tree-sitter. Va después de la tarea de Árboles genéricos (en curso), en una tarea propia. |
| 12 | Retirar `kimun.legacy` (el store viejo) | Depende del modelo semántico: el registro, los descriptores y `fields set` se reemplazan por clase, forma y proyección (§5.8 del diseño). No antes. |

## Respuestas con los principios del dueño (2026-12-01)

Son tres principios que el dueño dio para contestar la tabla de arriba:
1. **Los modelos son actores.** Los System One (Jev, Clef, Clairic) y los LLM (large y small) serán actores principales. Eso pide flexibilidad, transparencia y automatizar lo más posible. El sistema aprende de las correcciones y no necesita a una persona para cada cosa pequeña.
2. **No reimplementar lo que ya existe.** Lo nuevo es solo la capa Clojure: homoiconicidad, y s-expressions como datos y programas que ya son grafos.
3. **Dos nombres para los solapamientos.** Cuando dos vocabularios se solapan, se declaran un nombre canónico, que se usa directo, y la versión `{namespace}:{nombre}`, unidos al estilo SKOS.

Después agregó:
- **Compiladores deterministas** de Clojure a código, a Markdown y a Turtle, o al formato que usen los motores.
- **Lean** para probar invariantes, al drawer y al final de todo.
- **Cada store declara su namespace.** Así los stores se distinguen y se mapean con `{namespace}:{símbolo}`.
- **Qué es R y qué es A o B en `(R A B)`**, que tienen que distinguir los vocabularios.

Aprobó también:
- la dependencia de Python en el camino central, con un adaptador de larga vida;
- que los nombres canónicos salgan de los solapamientos ya medidos y que después los proponga Jev con una política.

| # | Respuesta revisada |
|---|---|
| 1 | Dos niveles de nombres. Un nombre canónico sin prefijo (`creador`, `Persona`), unido con `skos:exactMatch` o `skos:closeMatch` a cada `{namespace}:{nombre}`. Los contextos se llaman `vocab.<prefijo>`. Cada store declara su propio namespace (`desk:`, `kimun:`, …), y los mapeos entre stores usan la misma forma. |
| 2 | El autor del vocabulario, como `:observed`, con origen «compilado desde <fuente> <sha256>». |
| 3 | OWL RL completo, razonado por una herramienta existente (owlrl) mediante un adaptador. Lo que deduce entra como `:calculated`, con autor y versión. |
| 4 | Deducen, como calculado. Una corrección lo tumba y queda registrada. |
| 5 | Se funden: `def-type` es azúcar para `sh:NodeShape`, y valida pySHACL. |
| 6 | rdflib. |
| 7 | Un motor existente (Oxigraph o rdflib) sobre la proyección a Turtle. No hay traductor propio. |
| 8 | Clase más forma SHACL. |
| 9 | Los modelos son autores con versión, `:why` y probabilidad. Una política declarada como hook decide si un aporte se acepta solo, queda como propuesta o se descarta. Aceptar, descartar y reemplazar quedan como datos de aprendizaje. |
| 10 | La jerarquía por puntos pasa a ser `rdfs:subClassOf` calculado; el resto lo razona owlrl. |
| 11 | Solo tree-sitter; el parser propio se borra. |
| 12 | Sin cambio: el store viejo sale cuando exista la proyección clase más forma. |

**R frente a A y B.**
- En la gramática Clojure, R es la cabeza de la forma. Esa posición es sintáctica.
- Un término solo puede ir en esa posición si está declarado como propiedad: `relation`, o un `rdf:Property` u `owl:ObjectProperty`, `DatatypeProperty` o `AnnotationProperty` compilado.
- Ser propiedad es un tipo del término y no lo saca del grafo: una relación puede ser A o B de otra proposición, como en `(rdfs/subPropertyOf r1 r2)` o `(rdfs/domain r C)`.
- `DatatypeProperty` y `AnnotationProperty` exigen un literal en B, con los literales tipados de la tarea E. `ObjectProperty` exige un nodo.
- El compilador de vocabularios hace esta separación desde el `rdf:type` de cada término.

**Compiladores deterministas.** Clojure se compila a Turtle (para los motores), a Markdown (los documentos y `declare generate`) y a código. Cada compilador cumple tres cosas:
- produce los mismos bytes con la misma entrada;
- dice sus reglas;
- comprueba de vuelta cuando la proyección es reversible (principio 2 de `docs/v2/principios.md`).

Ya existen dos casos de esta familia: el export a specIR y `declare generate`.

## Decisión nueva (2026-12-01): un solo parser de Markdown se detuvo

La tarea `task-un-solo-parser-de-markdown-con-tree-sitter` se detuvo como pide su ACLARACIÓN 1, sin
borrar el parser propio ni cambiar código. La evidencia está en
`runs/subagents/2026-11-30-task-un-solo-parser-de-markdown-con-tree-sitter/`
(`unrepresentable-cases.txt` y `coverage-before.txt`).

**Qué se encontró:**
- Hoy los dos parsers dan el mismo AST sobre los 1817 `*.md` del repo. Pero eso es por
  construcción: cuando el pod no coincide con el parser propio, manda el parser propio.
- Unos 470 bloques los resuelve el parser propio, de 27 000. Casi todos se pueden rehacer desde el
  CST del pod: títulos setext, listas con `1)`, definiciones de enlace y líneas perezosas de cita.
- En 2 documentos, tree-sitter-markdown empareja las vallas de código de otra forma, y el CST no
  tiene nodo para bloques que el parser propio sí ve:
  - `runs/research/2026-11-16/sldb-features/01-capa-de-texto.md`: una valla cerrada en la misma
    línea, con 15 bloques afectados;
  - `test/fixtures/markdown/freeform_divergences.md`: 9 bloques afectados.

| # | Qué decidir | Opciones |
|---|---|---|
| 13 | Qué hacer con las vallas que tree-sitter empareja distinto | (a) Aceptar el AST de tree-sitter: cambia el AST de esos dos documentos. (b) Dejar las reglas de valla del perfil como corrección explícita después de parsear: queda un resto del parser propio. (c) Corregir la gramática en el pod, en Rust. |

**Decidido por el dueño el 2026-12-01: (a), «usemos treesitter en todo lo que se pueda».** Propuesta del coordinador, igual: (a). Lo establecido es tree-sitter (principio 2 del dueño: no
reimplementar), y los dos casos son raros, uno de ellos un fixture hecho para mostrar divergencias.

Mientras se decide, la tarea queda activa y sin ejecutar. La deuda del localizador de respaldo
(parte D) es independiente y puede ir sola.

## Estado del trabajo en curso

Lo actualiza el coordinador en cada vuelta del loop.

- **A.** `task-sacar-del-kernel-lo-que-no-es-kernel`: integrada en `0f8243db` y cerrada.
  - `envelope` y `author` pasaron a `ops`; las vistas, al grafo en memoria y el recorrido a `lib.views`.
  - `node-id` pasó a `base.ref`.
  - Consulta queda solo con Datalog.
- **B.** `task-arboles-y-anclaje-genericos-…`: integrada en `93702a36` y cerrada.
  - `kernel.trees` solo tiene el contrato de un lenguaje.
  - Markdown y Clojure se registran desde `lib.languages`.
  - Las anclas dan idéntico byte a byte antes y después.
  - ~~Deuda anotada: un localizador que no ubica ningún lenguaje lo lee el primero de la lista.~~
    **Corregido en el código (verificado 2026-12-13):** ningún lector se elige por el orden del
    registro. Un localizador interno que el lenguaje que acepta el archivo no lee lo lee el lenguaje
    marcado `:reads-unaccepted`, que `check-all` limita a uno
    (`src/kimun/kernel/trees/language.cljc:97-108`, `src/kimun/lib/languages.cljc:7-8`), y
    `translate-flat` lo excluye cuando es el mismo lenguaje del archivo
    (`src/kimun/kernel/anchoring/declared.cljc:94-104`). Sin ese lenguaje el ancla queda `:inner`
    con el motivo de reserva (`declared.cljc:87-88,100-104`), que es lo que fija
    `test/kimun/kernel/anchoring/declared_test.cljc:122`.
- **C.** `task-modulo-accion-del-kernel-primer-corte-con-hooks`: integrada en `d43265a4` y cerrada.
  - `def-hook` en `kimun/*.clj` y `kimun.kernel.action.hooks`, con condición Datalog, efectos calcular y rechazar, y las cuatro compuertas.
  - El puerto `ports.exec`, con la implementación en `ops` y sin sci en el kernel.
  - El guardia antes de escribir en todas las escrituras del SDK.
  - Las operaciones `(hooks)` y `(run-hook …)`.
  - Suite: 1243/0.
- **D.** `task-modulo-accion-segundo-corte-…`: integrada en `406ed639` y cerrada.
  - `(react)` dispara los hooks `:anchor-changed` sobre los nodos que Sostén ve movidos o sueltos. `(certainty)` no dispara nada.
  - Efectos nuevos: observar (con la huella del ancla) y proponer (`:proposed`, por primera vez).
  - Operaciones `(proposals)`, `(accept-proposal …)` y `(dismiss-proposal …)`. Descartar no borra nada.
  - `:when` puede recibir el sujeto.
  - Suite: 1248/0.
- **E.** `task-literales-tipados-y-textos-con-idioma-en-el-kernel`: integrada en `0ad63d54` y cerrada.
  - `#xsd/<tipo> "forma"`, `#lang/<etiqueta> "texto"` y `#inst` en las declaraciones.
  - Validación léxica XSD 1.1 en `kimun.kernel.graph.literal`.
  - Datalevin con `:literal/lexical`, `:literal/datatype` y `:literal/lang`.
  - Los 774 ids existentes no cambiaron, y el oráculo comprueba los nodos nuevos.
  - Suite: 1261/0.

**Lo que sigue depende de las decisiones de arriba:**
- el resto del modelo semántico: decisiones 1 a 9;
- `graph.types`: decisión 10;
- ~~los caminos de Markdown: decisión 11~~ — **cumplida el 2026-12-11** (`40331019`, cerrada en
  `53a794fb`): `blocks/parse` y `cst_ast` son pod-only y sin pod lanzan
  `:markdown/parser-unavailable` (`src/kimun/lib/markdown/blocks.cljc`); no queda parser
  in-process ni oráculo;
- el retiro de `kimun.legacy`: decisión 12. `kimun.legacy` ya no está en el código —
  `find src -path '*legacy*'` no devuelve nada —; la sustancia semántica de la decisión sigue
  abierta para el dueño.

Quedan en el drawer, con diseño abierto: documentos reversibles, propagar ediciones, editor estructural y editar diagramas.

Deuda menor anotada, **corregida el 2026-12-12 contra el código**: las dos quedaron saldadas.

- **Propuestas (tarea D, decisión a): persistidas.** Se guardan en `kimun/contributions.edn`,
  el registro de propuestas y decisiones versionado con el proyecto
  (`src/kimun/ops/sdk.cljc:58-60` lo declara; `src/kimun/ops/sdk.cljc:890-895` lo escribe en
  cada guardado). El registro sobrevive al cierre de la sesión: no hay estado en memoria que
  sea la única fuente.
- **Localizador sin lenguaje que lo ubique (tarea B): resuelto sin depender del orden.** El
  lector de un localizador que ningún lenguaje acepta lo marca `:reads-unaccepted`, y
  `check-all` admite como mucho uno o lanza `trees/bad-language`
  (`src/kimun/kernel/trees/language.cljc:97-108`); `src/kimun/lib/languages.cljc:7-8` afirma que
  el orden del registro no cambia ninguna respuesta y `:20-22` monta `default` con esa marca.
