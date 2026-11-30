# Decisiones pendientes para el dueño

> Lista del coordinador, abierta el 2026-11-30 por pedido del dueño («me dejas las decisiones
> pendientes para mañana»). Cada fila dice qué hay que decidir, qué propone el coordinador y dónde
> está el detalle. Mientras no se decida, nada de esto se implementa.

## Modelo semántico del grafo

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
  - Deuda anotada: un localizador que no ubica ningún lenguaje lo lee el primero de la lista. Se resuelve en la decisión 11.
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
- los caminos de Markdown: decisión 11;
- el retiro de `kimun.legacy`: decisión 12, que depende del modelo semántico.

Quedan en el drawer, con diseño abierto: documentos reversibles, propagar ediciones, editor estructural y editar diagramas.

Deuda menor anotada:
- las propuestas pendientes viven solo en la sesión viva y no se persisten (tarea D, decisión a);
- un localizador que ningún lenguaje ubica lo lee el primero de la lista (tarea B).
