FILE:desk/tasks/task-nombres-canonicos-con-skos-y-namespace-por-store.md
---
sldb:
  by: agent
  at: '2026-11-30T15:14:01Z'
  authority: generated
  via: save_document_payload
id: task-nombres-canonicos-con-skos-y-namespace-por-store
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Nombres canonicos con SKOS y namespace por store

## Rationale

_Explain why this task exists or the business driver behind it._

Principio 3 del dueño (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño» y respuesta 1): cuando dos vocabularios se solapan se declara un nombre canónico, que se usa directo, y la versión {namespace}:{nombre}, unidos con skos:exactMatch o skos:closeMatch. Cada store declara su propio namespace y los mapeos entre stores usan la misma forma. Aprobó que los nombres canónicos iniciales salgan de los solapamientos ya medidos (y más adelante los proponga Jev con una política, que es otra tarea).

## Goal

_Describe the concrete result this task must produce._

Un contexto canónico vocab.canon con nombres sin prefijo usables directo en las declaraciones (creator, Person, Organization, title, created, label, …), cada uno unido por skos:exactMatch/closeMatch a los términos de los vocabularios compilados; cada proyecto declara su namespace; la referencia canónica kimun.kernel.base.ref entiende ns:nombre; y ns:nombre resuelve entre stores por los mismos mapeos SKOS.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Medición de solapamientos: operación del SDK (vocab-overlaps) | (vocab-overlaps {:prefixes [...]}) de solo lectura, en kimun.lib.rdf.overlaps, sobre los contextos vocab.* compilados: agrupa términos de vocabularios distintos cuyo nombre local coincide sin distinguir mayúsculas o cuyo rdfs:label/skos:prefLabel en inglés coincide normalizado (minúsculas, sin espacios ni guiones); devuelve [{:key :terms [{:ref :kind :label}] :asserted [proposiciones owl:equivalentClass/equivalentProperty/skos:exactMatch/rdfs:subPropertyOf/ rdfs:subClassOf que ya existen entre ellos]}] ordenado por :key. La salida completa va a la evidencia. (B) resources/kimun/vocab/canon.clj, ns vocab.canon con {:iri "urn:kimun:canon:" :how :declared :by "kimun"}, escrito a mano (no compilado) con el orden de los compilados: primero las relation ordenadas por nombre, luego las proposiciones ordenadas por la forma impresa de [A R B]. Conjunto inicial CERRADO (no se agregan otros en esta tarea; los grupos de (A) que queden fuera se listan en la evidencia como candidatos para la política de propuestas), con ancla, clase y etiqueta en español: creator (ancla dcterms/creator, :object, "creador"), contributor (dcterms/contributor, :object, "colaborador"), publisher (dcterms/publisher, :object, "editor"), title (dcterms/title, :datatype, "título"), description (dcterms/description, :datatype, "descripción"), created (dcterms/created, :datatype, "creado"), modified (dcterms/modified, :datatype, "modificado"), identifier (dcterms/identifier, :datatype, "identificador"), subject (dcterms/subject, :object, "tema"), license (dcterms/license, :object, "licencia"), label (rdfs/label, :annotation, "etiqueta"), comment (rdfs/comment, :annotation, "comentario"), Person (foaf/Person, clase, "Persona"), Organization (org/Organization, clase, "Organización"), Agent (prov/Agent, clase, "Agente"), Document (foaf/Document, clase, "Documento"). Cada nombre canónico es (relation <n> "<doc>" {:kind k}) o término de clase con (rdf/type <n> rdfs/Class), con (skos/prefLabel <n> #lang/en "<n>") y (skos/prefLabel <n> #lang/es "<etiqueta de la lista>") y (skos/exactMatch <n> <ancla>). Los demás términos del grupo de (A) cuya :key es el nombre canónico en minúsculas se unen así: skos:exactMatch si las fuentes afirman entre él y el ancla owl:equivalentClass, owl:equivalentProperty o skos:exactMatch (en cualquier sentido), y skos:closeMatch en cualquier otro caso (incluidos rdfs:subPropertyOf como dcterms:creator -> dc:creator, y schema:* sin afirmación). Normalización de (A): NFKD, se quitan las marcas diacríticas, minúsculas, y se conservan solo [a-z0-9]. (C) Uso directo: en kimun/*.clj un símbolo sin calificar (sin "/") cuyo nombre es igual, con mayúsculas y minúsculas exactas, a un nombre de vocab.canon, y que no es una relación ni un tipo declarado en el contexto actual, resuelve a ese término canónico en cualquier posición (R, A o B); vocab.canon se carga en cuanto una declaración usa uno de sus nombres o lo requiere. Si el contexto declara uno propio con el mismo nombre, gana el propio y `declare read` da la advertencia :canon/shadowed con el nombre y el archivo. Cualquier otro símbolo resuelve como hoy. (D) Namespace por store: forma (store-namespace <prefijo> {:iri "<IRI absoluto>"}) en kimun/*.clj; un proyecto declara cero o una (dos -> :declare/duplicate-namespace); prefijo con ^[a-z][a-z0-9-]*$, distinto de los prefijos de kimun.kernel.base.ref (term, at, doc, files, generated, prop, rel, view), de los de resources/kimun/vocab/sources.edn y de canon (si no :declare/reserved-namespace). Otros stores se nombran con (store-link <prefijo> {:iri "<IRI>"}), con las mismas reglas de nombre, sin cargar nada de ese store. Este repo declara en kimun/namespace.clj (store-namespace kimun {:iri "urn:kimun:store:kimun:"}) y (store-link desk {:iri "urn:kimun:store:desk:"}). El compilador a Turtle (kimun.lib.rdf.iri) usa el IRI del store para los términos del proyecto en lugar de urn:kimun:term:, y su inversa también. (E) kimun.kernel.base.ref: un string <ns>:<nombre> con <ns> que cumple ^[a-z][a-z0-9-]*$ y no es un prefijo propio de ref se parsea como {:kind :term :ns ns :name nombre} y render lo devuelve igual; sin :ns, todo queda como hoy. Antes del cambio se mide que ningún término existente de este repo tenga ":" en su nombre (si alguno lo tiene, se lista y el REPORT dice qué pasa con él); ningún id existente cambia. (F) Resolución entre stores: resolve-ref de <ns>:<nombre> resuelve con ns = namespace propio -> el término local; ns = prefijo de vocabulario -> el término de vocab.<ns> (si el vocabulario no está cargado, se carga); ns = canon -> el canónico; ns = un store-link -> un término externo con :exists true solo si alguna proposición de la sesión lo une por skos:exactMatch o skos:closeMatch, y :exists false si no; ns desconocido -> ref/unknown-namespace. La respuesta de resolve-ref gana :matches [{:ref :relation "skos:exactMatch"|"skos:closeMatch"}] en ambos sentidos, y :canonical (el nombre canónico si lo hay). (G) Docs: AGENTS.md no cambia; nota fechada en docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.2. FUERA: que Jev u otro modelo proponga canónicos (tarea de contribuciones), razonar sobre exactMatch, cargar declaraciones de otro store, cambios en la cara web salvo lo que rompa sus pruebas.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-canon, rama feat/canon-names, desde main con la tarea de vocabularios ya integrada. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Orden: (1) medición de ":" en nombres y vocab-overlaps con prueba sobre dos vocabularios pequeños de test/fixtures/vocab/; (2) ref con pruebas en test/kimun/kernel/base/ref_test.cljc (parse/render de ns:nombre, prefijos reservados siguen ganando, ids sin cambio); (3) store-namespace/store-link con sus errores; (4) vocab.canon y la resolución directa con :canon/shadowed; (5) resolve-ref entre stores y el IRI del store en el compilador Turtle. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md). Evidencia en runs/subagents/2026-11-30-task-nombres-canonicos/: overlaps.edn, la medición de ":", declare anchors y (certainty) antes y después (idénticos), y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; idéntico antes y después)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun '(resolve-ref "dcterms:creator")' devuelve :canonical creator y sus :matches; '(resolve-ref "kimun:RingZeroNamespace")' resuelve el término local

## Done When

_Name the observable condition that makes the task complete._

vocab.canon existe con el conjunto inicial y sus exactMatch/closeMatch según las reglas; un nombre canónico se usa sin prefijo en kimun/*.clj; este repo declara su namespace kimun y el link desk; ref entiende ns:nombre sin cambiar ids; resolve-ref resuelve entre stores con :matches; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-nombres-canonicos/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-nombres-canonicos-con-skos-y-namespace-por-store: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

