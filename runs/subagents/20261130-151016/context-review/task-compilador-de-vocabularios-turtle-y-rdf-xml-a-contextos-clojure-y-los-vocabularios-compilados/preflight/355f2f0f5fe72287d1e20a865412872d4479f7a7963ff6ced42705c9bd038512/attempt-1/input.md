FILE:desk/tasks/task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados.md
---
sldb:
  by: agent
  at: '2026-11-30T15:10:11Z'
  authority: generated
  via: create_document
id: task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Compilador de vocabularios Turtle y RDF-XML a contextos Clojure y los vocabularios compilados

## Rationale

_Explain why this task exists or the business driver behind it._

El dueño decidió el 2026-11-30 que los vocabularios se dejan compilados de antemano («si la conversión a clojure se va a hacer cada vez, me hace mucho más sentido dejarlo compilado desde antes») y el 2026-12-01 respondió las decisiones 1, 2 y 6 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): los contextos se llaman vocab.<prefijo>; el autor de un vocabulario compilado es el autor del vocabulario, como :observed, con origen «compilado desde <fuente> <sha256>»; el lector es rdflib. Además fijó qué es R y qué es A o B en (R A B): R es la cabeza sintáctica y solo puede ser un término declarado como propiedad; el tipo de propiedad decide qué puede ser B; el compilador hace esa separación desde el rdf:type de cada término. Diseño: docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §2, §4.2-§4.4, §5.2-§5.4.

## Goal

_Describe the concrete result this task must produce._

`kimun vocab compile <fuente> --prefix p` escribe un contexto Clojure determinista vocab.<p> en resources/kimun/vocab/<p>.clj, separando propiedades (relation con su clase :object/:datatype/:annotation/ :property) de clases e individuos (términos), con nodos anónimos como términos por huella y listas como vectores, anclado a su fuente por sha256 y comprobado de vuelta por isomorfismo contra la fuente con las pérdidas informadas; los 15 vocabularios medidos más dc, vcard y vann quedan compilados en el repo y se cargan solo cuando una declaración los requiere.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Fuentes versionadas en resources/kimun/vocab/sources/<p>.<ttl|rdf>. Las 15 medidas se copian de /tmp/vocabs-data.XJz9/ si existe, si no se bajan de su URL oficial; su sha256 tiene que coincidir con runs/research/2026-11-30-vocabularios/fuentes.sha256 (si una URL ya sirve otro contenido, se usa la copia de /tmp; si tampoco existe, se registra el sha256 nuevo y el REPORT lo dice). Las tres nuevas se bajan de: dc = https://www.dublincore.org/specifications/dublin-core/dcmi-terms/dublin_core_elements.ttl, vcard = https://www.w3.org/2006/vcard/ns.ttl, vann = https://vocab.org/vann/vann-vocab-20100607.rdf (si alguna URL falla, la equivalente que publique el mismo editor, anotada). Manifiesto resources/kimun/vocab/sources.edn: {<prefijo> {:file :url :sha256 :iri :format :author}}, con los IRI de runs/research/2026-11-30-vocabularios/deps.py (NS). :author = título del owl:Ontology (dcterms:title, si no rdfs:label, si no dc:title) más su owl:versionInfo o dcterms:modified, tal como aparece en la fuente; si la fuente no tiene owl:Ontology, "<prefijo en mayúsculas> <primeros 8 hex del sha256>". (B) Adaptador: operación nueva `triples` {"text", "format"} en kimun_semantic que devuelve todas las tripletas como [{"s": T, "p": T, "o": T}] con T = {"iri": s} | {"bnode": id} | {"literal": lex, "datatype": IRI|null, "lang": s|null}, en el orden de N-Triples ordenadas; la expone SemanticEngine/triples. (C) Kernel (kimun.kernel.graph, kimun.kernel.base.canon solo si hace falta y con bb oracle comprobándolo): (1) `relation` acepta un tercer argumento opcional {:kind :object|:datatype|:annotation|:property}; sin él es :property; queda en el registro de la relación. (2) Regla R/A/B: la cabeza R de una proposición tiene que ser una relación declarada (relation o compilada), si no :graph/undeclared-relation; si la relación es :object, B tiene que ser un nodo (no literal), si no :graph/bad-object-kind; si es :datatype o :annotation, B tiene que ser un literal, si no :graph/bad-object-kind; :property admite ambos. Antes de activar la regla se mide sobre kimun/*.clj de este repo qué proposiciones la violan; las que usen una relación no declarada se arreglan declarándola en el mismo archivo (y se listan en la evidencia). (3) Término por IRI: tag de lector #iri "<IRI absoluto>" -> el nodo {:term "<IRI>" :iri true}, para IRIs de un espacio sin vocabulario compilado. (4) Literal con tipo fuera de los 14 validados por kimun.kernel.graph.literal: tag #typed ["<forma léxica>" "<IRI del tipo>"] -> {:literal :datatype "<IRI>"} sin validación léxica (rdf:HTML, xsd:token, geo:wktLiteral…). (5) Colección como B: un vector de nodos; node-kind :collection; su identidad es canon del vector. (6) Ninguno de los ids existentes cambia (se compara (certainty), declare anchors y el conteo de proposiciones antes y después). Los nodos nuevos se agregan a test/fixtures/nodes.edn y bb oracle los comprueba. (D) Compilador kimun.lib.rdf.vocab (puro sobre la lista de tripletas) y la cara kimun.face.cli.commands.vocab: `kimun vocab compile <fuente> --prefix p [--iri I] [--out F]` (salida por defecto resources/kimun/vocab/<p>.clj). Separación por rdf:type: propiedad = tipo en {rdf:Property, owl:ObjectProperty, owl:DatatypeProperty, owl:AnnotationProperty, owl:FunctionalProperty, owl:InverseFunctionalProperty, owl:TransitiveProperty, owl:SymmetricProperty, owl:AsymmetricProperty, owl:ReflexiveProperty, owl:IrreflexiveProperty, owl:OntologyProperty}, con :kind por precedencia ObjectProperty (o Transitive/Symmetric/Asymmetric/Reflexive/ Irreflexive/InverseFunctional) -> :object, DatatypeProperty -> :datatype, AnnotationProperty -> :annotation, si no :property; si una fuente declara a la vez :object y :datatype, :property y se informa. Propiedad -> (relation <local> "<doc>" {:kind k}), doc = rdfs:comment en inglés, si no el primero, si no rdfs:label, si no el IRI. Clases (rdfs:Class, owl:Class, rdfs:Datatype) e individuos (todo IRI del espacio del vocabulario que no es propiedad) son términos y su tipo es la proposición (rdf/type x C). Nodo anónimo -> término _<20 hex del sha256 de canon del vector ordenado de sus pares [p o], con los anónimos anidados ya reemplazados por su nombre>; un ciclo entre anónimos es pérdida informada. rdf:List bien formada -> vector como B; mal formada, se deja como tripletas rdf:first/rdf:rest. Términos de otro espacio con vocabulario compilado -> <alias>/<local> y el (:require [vocab.<q> :as <q>]) correspondiente; sin vocabulario compilado -> #iri. Literales: los 14 tipos con #xsd/, con idioma #lang/, el resto #typed. Archivo: (ns vocab.<p> "<doc>" {:iri I :source "resources/kimun/vocab/sources/<f>" :source-sha256 H :compiler "kimun vocab compile <versión del compilador>" :how :observed :by "<:author>" :origin "compilado desde <url> <sha256>"} (:require ...)); después las relation ordenadas por nombre local, luego las proposiciones ordenadas por la forma impresa de [A R B]; una forma por línea; pr-str para los strings. Dos corridas dan bytes idénticos. Lo que una tripleta no pueda escribirse (por ejemplo una :annotation con un IRI como objeto, que la regla R/A/B rechaza) no se escribe y va a la lista de pérdidas. (E) Carga: las proposiciones de un contexto vocab.* entran con :how :observed y :by el :by de su ns (lib.session lee esa metadata). Un (:require [vocab.prov :as prov]) en kimun/*.clj busca resources/kimun/vocab/prov.clj en el classpath (bb.edn ya incluye resources) y lo carga con sus propios :require; solo se cargan los requeridos y sus dependencias; prov/x resuelve a la relación o término de vocab.prov. Una sesión sin requires no tiene ninguna proposición vocab.*. Si cargar schema cuesta más de 10 s, se mide y el REPORT lo anota (la caché .edn de §5.3 queda fuera). (F) Anclaje: kimun/vocab.clj de este repo declara (relation compiled-from "…") y, por vocabulario, (compiled-from (at "resources/kimun/vocab/<p>.clj") (at "resources/kimun/vocab/sources/<f>")); `kimun vocab check [p]` recalcula el sha256 de cada fuente y lo compara con :source-sha256 (distinto -> :vocab/stale), y corre la ida y vuelta. (G) Ida y vuelta: compilar -> cargar el .clj en una sesión -> (export-rdf {:contexts #{"vocab.<p>"}}) de la tarea anterior -> isomorphic contra la fuente. Las pérdidas se informan por categoría (anotación con objeto IRI, ciclo de anónimos, procedencia agregada por la reificación, que se excluye de la comparación), nunca se callan. (H) Se compilan los 18: rdf, rdfs, owl, skos, dcterms, dc, foaf, prov, time, org, dcat, odrl, qudt, sioc, geo, vcard, vann, schema. FUERA: nombres canónicos y namespace por store, razonamiento, SHACL (el vocabulario sh lo compila la tarea de razonamiento), capa de gramática siempre cargada, la caché .edn, SPARQL.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-vocab, rama feat/vocab-compile, desde main con la tarea del compilador Turtle ya integrada. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Un vocabulario por proceso (schema solo, memcap 3 GB; si no cabe, se mide y se anota). Orden: (1) cambios del kernel con pruebas (test/kimun/kernel/graph/ y fixtures) y la medición previa de la regla R/A/B; (2) operación triples del adaptador con pytest; (3) compilador puro con pruebas sobre una fuente pequeña hecha a mano (test/fixtures/vocab/mini.ttl con cada caso: las cuatro clases de propiedad, anónimo anidado, lista, literal #typed, término externo); (4) cara CLI y carga por :require (prueba: sesión sin requires, sesión con prov); (5) compilar los 18 y la ida y vuelta de cada uno. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md). Evidencia en runs/subagents/2026-11-30-task-vocabularios-compilados/: medición R/A/B, roundtrip/<p>.txt por vocabulario (isomorfo o pérdidas por categoría), sha256 de dos compilaciones por vocabulario, tiempo de carga de schema y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias, con los nodos nuevos)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun vocab check (los 18 sin :vocab/stale; ida y vuelta isomorfa o con pérdidas por categoría)
- compilar dos veces cada vocabulario da el mismo sha256

## Done When

_Name the observable condition that makes the task complete._

Los 18 vocabularios están en resources/kimun/vocab/<p>.clj con sus fuentes y sources.edn, compilados de forma determinista, con propiedades como relation con :kind y clases e individuos como términos; la regla R/A/B rige en el kernel; cargar es por :require y solo carga lo requerido; vocab check da cada ida y vuelta con sus pérdidas; los ids existentes no cambian; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-vocabularios-compilados/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

