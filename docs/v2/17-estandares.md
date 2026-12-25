---
estado: vigente
posee: manual de estándares W3C y otros que cumple cada rol
fuentes: [components/rdf/, components/semantic-engine/, components/shacl/, components/reasoner/, components/sparql/, adapters/semantic/]
al: 2026-12-21
---

# Estándares que usa kimun

Coordinador de SLDB_1, 2026-12-03, a pedido del dueño: *"acá estaría bueno dejar un manual con todo lo que hay en W3C"*. Su regla para todo: *"no veo pa' qué inventar algo que ya está escrito, y eso vale para absolutamente todo"*.

Este manual dice qué estándar cumple cada rol en kimun, en qué estado está y qué pieza de sldb reemplaza. Antes de diseñar un formato, un vocabulario, un lenguaje de reglas o un mapeo, se busca aquí. Si ningún estándar calza, se dice por qué en el diseño.

Origen: la absorción de sldb en kimun, `SLDB_1/sala/2026-12-02-migracion-kimun/` (`como-funciona.md` §2 y §4, y las rondas `coordinador-a-kimun*.md` / `kimun-a-coordinador*.md`).

**Estados:**
- **en uso:** compilado y usado por el código;
- **compilado:** el vocabulario está en `resources/kimun/vocab/packages/`, pero ningún código depende de él todavía;
- **acordado:** decidido el 2026-12-03 para la absorción de sldb, aún sin implementar;
- **puerta abierta:** no se implementa ahora, pero el diseño no debe cerrarla.

## 1. Datos y significado

| Estándar | Rol en kimun | Estado | Reemplaza en sldb |
|---|---|---|---|
| **RDF 1.1** (W3C) | Una proposición `(R A B)` es una tripleta: R es el predicado, A el sujeto y B el objeto (`drafts/diseno-modelo-semantico-del-grafo.md` §3) | en uso (`components/rdf/src/kimun/rdf/turtle.cljc`) | aristas del índice, `RelationDoc` |
| **RDF 1.2 / RDF-star** (W3C) | Proposiciones sobre proposiciones (`prop:<id>` con `:by`, `:how`, `:replaces`) | acordado como forma de llevar la reificación a otros motores | — |
| **Turtle, TriG, N-Quads, N-Triples, RDF/XML** (W3C) | Formatos de intercambio. TriG es la proyección determinista que leen el adaptador semántico y SPARQL | en uso (`components/semantic-engine/src/kimun/semantic_engine/engine.cljc`) | — |
| **RDFS** (W3C) | Clases, subclases y jerarquía por puntos (`UI.view.dashboard` bajo `UI.view` es `rdfs:subClassOf`) | en uso | herencia de modelos |
| **OWL 2** (W3C) | Axiomas de los vocabularios importados, razonados con `owlrl`. No es el lenguaje de los modelos propios | en uso (`components/reasoner/src/kimun/reasoner/core.cljc`) | — |
| **SKOS** (W3C) | Etiquetas, conceptos, esquemas de estados, equivalencias entre stores (`broader`, `exactMatch`, `closeMatch`) | en uso (`kimun/desk.clj`, `TaskStatus`) | `KnowledgeTag`, DAG semántico, equivalencias |
| **Dublin Core Terms** (DCMI) | Campos comunes de un documento: `identifier`, `title`, `abstract`, `created`, `requires`, `subject` | en uso (`kimun/desk.clj`) | campos base de `StructuredNLDoc` |
| **PROV-O** (W3C) | Quién escribió qué y en qué actividad: `prov:wasAttributedTo`, `wasGeneratedBy`, `wasRevisionOf`. Una escritura es una `prov:Activity` con `wasAssociatedWith`, `used`, `generated`, `startedAtTime` y `endedAtTime` | en uso para atribución (`turtle.cljc`); acordado para las actividades de escritura | bloque `Provenance`, journal, actor de escritura |
| **OWL-Time** (W3C) | Instantes, intervalos y duraciones | compilado | fechas sueltas en frontmatter |
| **ODRL 2.2** (W3C) | Permisos y obligaciones, si una política de edición o de aportes necesita expresar quién puede qué | compilado | — |
| **DCAT 3, ORG, FOAF, vCard, SIOC, QUDT, GeoSPARQL, schema.org, VANN, DC Elements** | Vocabularios disponibles para los paquetes que los necesiten | compilado | — |
| **Hydra Core** (borrador de un *Community Group* del W3C, no una recomendación) | Describe las APIs HTTP: `hydra:ApiDocumentation`, `supportedClass`, `supportedOperation`, `method`, `expects`, `returns` y `Collection`. No cubre CLI ni MCP. Donde un framework genera OpenAPI desde el código, esa es la fuente que se lee | compilado; estándar para describir APIs (dueño, 2026-12-17) | — |

## 2. Validar, consultar y razonar

| Estándar | Rol en kimun | Estado | Reemplaza en sldb |
|---|---|---|---|
| **SHACL Core** (W3C) | Forma de cada clase: campos, cardinalidad, tipo, patrón y valores permitidos. `def-projection` lee sus facetas para la plantilla y los formularios | en uso (`components/shacl`, `components/typed-document`) | validadores pydantic, `field_schema` |
| **SHACL-SPARQL y SHACL-AF** (W3C) | Restricciones entre campos y entre nodos, unicidad, agregaciones y reglas. Ya están encendidos: `pyshacl.validate(..., advanced=True)` en `adapters/semantic/kimun_semantic/ops.py` | disponible; acordado como el lugar de lo que SHACL Core no expresa, sin dialecto propio | `RuleDoc` |
| **EARL 1.0** (W3C) | Describe el resultado de una prueba: `earl:Assertion` une quién la corrió, el `subject`, el `test` (`TestCase`) y su `result`, un `TestResult` con `outcome` (`passed`, `failed`, `cantTell`, `inapplicable`, `untested`) | compilado; vocabulario del aspecto de testeo de specIR (dueño, 2026-12-18) | — |
| Hooks de kimun (`def-hook`) | Lo que depende de estado fuera del grafo (disco, git, tests) o que debe rechazar en caliente al escribir. No es un estándar: es la extensión prevista | en uso (`components/action/src/kimun/action/hooks.cljc`) | reglas procedimentales |
| **SPARQL 1.1** (W3C) | Consulta portable entre motores, con *property paths* (`rdfs:subClassOf+`, `skos:broader*`) | en uso (`components/sparql/src/kimun/sparql/core.cljc`, `pyoxigraph`); acordado como la consulta portable del Anillo 2 | consultas del store |
| Datalog | Consulta del Anillo 0 sobre la DB en memoria, la que usan `support` y `action` sin I/O. No es un estándar W3C: queda como consulta interna | en uso (`components/datom-mapping/src/kimun/datom_mapping/datalog.cljc`) | — |

## 3. Anclar y direccionar

| Estándar | Rol en kimun | Estado | Reemplaza en sldb |
|---|---|---|---|
| **Web Annotation Data Model** (W3C, `oa:`) | La forma estándar de `(at archivo trozo)`: `oa:SpecificResource` con `oa:hasSource` y `oa:hasSelector`. `TextQuoteSelector` sirve para un símbolo o bloque, `TextPositionSelector` o `FragmentSelector` (RFC 5147, `#line=`) para un rango, y `refinedBy` para componer. Sostén guarda por dentro sus huellas por nodo AST | acordado; vocabulario `oa:` compilado (`resources/kimun/vocab/oa.clj`, desde `https://www.w3.org/ns/oa.ttl`, sin `:lost`); en uso en la proyección de `(at …)` (`components/rdf/src/kimun/rdf/turtle.cljc`, regla `:anchor`): cada ancla de una parte de un archivo es un `oa:SpecificResource` con `oa:hasSource` (el archivo, `at:<ruta>`) y, si se pasa su resolución (`:anchors`, `resolved-anchors`), un `TextQuoteSelector` con el texto íntegro de sus líneas y un `FragmentSelector` RFC 5147 `line=s,e`; `export-rdf` y `export-rdf-check` la calculan sobre los archivos de ahora (`components/sparql/src/kimun/sparql/sdk.cljc`, `anchor-resolution`). La composición `refinedBy` existe en el localizador: un paso `{:in <lenguaje>}` sigue dentro del contenido de una parte, a cualquier profundidad (`components/anchoring/src/kimun/anchoring/declared.cljc`, `04` §7.1); el ancla recursiva se exporta con el texto exacto de la parte más interna y un `FragmentSelector` con líneas del archivo. La cadena no se exporta como `oa:refinedBy`: haría falta un selector por nivel con líneas relativas al contenido de la parte de afuera, y el `FragmentSelector` ya da las líneas del archivo | `AnchorDoc`, `CodeAnchorDoc`, `code_ref`, `doc_anchor_value` |
| **RFC 3986 (URI) / RFC 3987 (IRI)** (IETF) | Identidad de todo término bajo el `store-namespace` (`<IRI del store><nombre entero codificado con %>`) o el `store-link` de su prefijo. kimun no conoce ninguna gramática de direcciones: las direcciones `st/…` y `se/…` de sldb (`one-address-grammar-two-spaces.md`) son términos comunes cuyo nombre es la dirección, y su dialecto lo declara sldb como modelo, en el paquete `sldb/addresses` (clases, relaciones y formas SHACL con `sh:pattern`); lo que cae bajo un `se/<tag>` es `members-under` del concepto (`components/typing/src/kimun/typing/members.cljc`) | en uso (`components/rdf/src/kimun/rdf/iri.cljc`; dialecto de sldb en `kimun/packages/sldb/addresses/`) | las cuatro grafías de dirección de sldb |
| **tree-sitter** (no es W3C: es el parser común) | Una sola capa de lectura de código y Markdown: un adaptador genérico más una tabla por gramática, con salida en Web Annotation | en uso para Markdown, Clojure, Python, JavaScript, TypeScript, TSX y SQL por un solo adaptador genérico (`components/code/src/kimun/code/anchors.cljc` + una tabla por gramática en `components/code/src/kimun/code/grammars.cljc`); sus anclas de símbolo (`{:symbol …}`) salen como Web Annotation con la misma regla `:anchor` que las de Markdown (`components/rdf/test/kimun/rdf/turtle_test.cljc`, `code-anchors-are-web-annotation-specific-resources`, 2026-12-14); falta la salida en Web Annotation de las anclas de documento. YAML (`tree-sitter-yaml` 0.7.2) en el pod desde 2026-12-04, como lenguaje `:yaml` (`components/yaml/src/kimun/yaml/anchors.cljc`), y las tablas de pipes leídas del `pipe_table` del CST (`lib/markdown/tables.cljc`). Para un lenguaje dentro de otro (frontmatter yaml, código con cerca, texto inline, docstrings), el estándar son las **inyecciones** (`injections.scm`); en kimun la inyección se declara por caso con el paso `{:in <lenguaje>}` del localizador y el `:content` de cada lenguaje, sin consultar `injections.scm`, y por modelo con lo que ve un lector (`:front`, `:tables`); cuánto se baja lo declara cada caso o modelo (`04` §7.1) | lectores `code/` de sldb |

## 4. Comportamiento

| Estándar | Rol en kimun | Estado | Reemplaza en sldb |
|---|---|---|---|
| **SCXML** (W3C, *State Chart XML*) | Modelo del ciclo de vida de un nodo: la máquina se liga a los nodos que gobierna con los términos de SHACL, como una *property shape*: `(sh/targetClass M C)` (se aplica a toda instancia SHACL de `C`, subclases incluidas) y `(sh/path M r)` (la propiedad del nodo que guarda su estado actual). El estado de un nodo es el valor vigente de esa propiedad, y una transición devuelve las mutaciones de las propiedades del nodo: la del estado más cada `<assign>`. Se toma la semántica (`state`, `initial`, `final`, `transition` con `event`, `cond` y `target`), no el XML ejecutable: `<script>`, `<invoke>` y `<send>` no entran. `final` es el `terminal` de sldb. `on_delete` es la transición de cierre que dispara una retractación. Deshacer es una transición inversa o un `:replaces`, nunca un borrado de historia | en uso como modelo y evaluador puro (`resources/kimun/vocab/scxml.clj`, paquete `vocab/scxml` declarado a mano; `components/scxml/src/kimun/scxml/machine.cljc`). SCXML no publica un vocabulario RDF: los términos son los nombres de sus elementos y atributos (SCXML 1.0, REC 2015-09-01) bajo `http://www.w3.org/2005/07/scxml#`. Un elemento anidado es la relación con el nombre del hijo (`(scxml/state M s)`, `(scxml/transition s t)`, `(scxml/assign t a)`), un atributo la relación con su nombre (`initial`, `event`, `cond`, `target`, `location`, `expr`, `datamodel`) y la raíz es la clase `scxml/scxml`. `cond` es Datalog en EDN, la convención de `def-hook :when`, o `"conforms"`: se cumple si el sujeto no tiene ninguna `sh:Violation` de sus formas SHACL, y sin motor SHACL la transición se niega; `<assign>` es el `sets` de sldb; `on_delete` es la transición del evento `retract`. `check-machine` exige el enlace (un `sh:targetClass` y un `sh:path`) y `check-change` reconoce un cambio de estado por él. Falta disparar acciones al tomar una transición (punto 10) | `RelationDoc.attributes` (`sets`, `terminal`), `transitions evaluate` |

## 5. Motores del Anillo 2 (puerta abierta)

El dueño pidió que la base persistente pueda montarse algún día sobre Postgres, Neo4j u otro motor. Los mapeos ya están escritos:

| Estándar | Para qué |
|---|---|
| **R2RML / Direct Mapping** (W3C) | De RDF a tablas relacionales (Postgres): una tabla de proposiciones con sus metadatos |
| **RDF-star a grafo de propiedades** (el mapeo de `neosemantics`) | De RDF a Neo4j: cada proposición es un nodo con aristas `SUBJECT` y `OBJECT`, así una proposición puede ser extremo de otra |
| **ISO GQL (ISO/IEC 39075) y SQL/PGQ (SQL:2023)** (ISO) | Consulta de grafos en motores de grafo y en SQL. Es la vía nativa del motor; la portable sigue siendo SPARQL |

## 6. Cómo se agrega un estándar

1. Si es un vocabulario RDF, se compila con `kimun.vocabulary.compiler` (Turtle o RDF/XML a `vocab.<p>`, con comprobación de vuelta y `:lost`) y queda como paquete en `resources/kimun/vocab/packages/`.
2. Si no publica RDF (SCXML), se declaran sus términos con los nombres del estándar, bajo su namespace oficial, y la fila de este manual dice de dónde salen.
3. Se agrega la fila aquí, con su estado.
