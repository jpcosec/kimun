FILE:desk/tasks/task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador.md
---
sldb:
  by: agent
  at: '2026-11-30T15:11:51Z'
  authority: generated
  via: create_document
id: task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-compilador-clojure-a-turtle-y-adaptador-semantico-python-de-larga-vida
- task-nombres-canonicos-con-skos-y-namespace-por-store
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Razonamiento OWL RL y formas SHACL por el adaptador

## Rationale

_Explain why this task exists or the business driver behind it._

Respuestas del dueño 3, 4, 5 y 10 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): OWL RL completo, razonado por una herramienta existente (owlrl) mediante un adaptador, y lo que deduce entra como :calculated con autor y versión; rdfs:domain y rdfs:range deducen, como calculado, y una corrección lo tumba y queda registrada; def-type es azúcar para sh:NodeShape y valida pySHACL; la jerarquía por puntos pasa a ser rdfs:subClassOf calculado y el resto lo razona owlrl. Principio 2: no se reimplementa un razonador ni un validador. Diseño: docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.5 y §5.6 (donde dice «reglas Datalog» rige la respuesta del dueño: lo hace owlrl).

## Goal

_Describe the concrete result this task must produce._

(reason) proyecta la sesión a TriG, la razona con owlrl en el adaptador y devuelve a la sesión lo deducido como :calculated :by "owlrl <versión>", rehecho desde cero en cada corrida y sin lo que el usuario corrigió; la jerarquía por puntos es rdfs:subClassOf calculado y kimun.kernel.graph.types pierde esa convención; def-type se expande a sh:NodeShape y (validate-shapes) valida con pySHACL dando hallazgos con nombres de sh:ValidationResult; una forma solo rechaza una escritura por un hook de Acción adoptado.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Capa de gramática siempre cargada: vocab.rdf, vocab.rdfs, vocab.owl, vocab.prov y vocab.sh se cargan en toda sesión (el resto sigue por :require). vocab.sh se compila con `kimun vocab compile` desde https://www.w3.org/ns/shacl.ttl, con su fuente y sha256 en resources/kimun/vocab/sources/ y sources.edn como los demás, y su ida y vuelta en la evidencia. (B) Adaptador kimun_semantic, operaciones nuevas: reason {"text", "format": "trig", "profile": "rdfs"|"owlrl"} -> {"engine": "owlrl <versión>", "inferred": "<N-Quads ordenadas de lo deducido que no estaba en la entrada, sin tripletas con un nodo anónimo creado por owlrl y sin axiomáticas de RDF/RDFS/OWL cuyo sujeto no aparece en la entrada>"} usando owlrl.DeductiveClosure(OWLRL_Semantics o RDFS_Semantics, axiomatic_triples=False) sobre la unión de los grafos; validate {"data": {"text", "format"}, "shapes": {"text", "format"}} -> {"engine": "pyshacl <versión>", "conforms": bool, "results": [{"focus", "path", "value", "severity", "source_shape", "constraint_component", "message"}]} con pyshacl.validate(inference="none", advanced=True). Errores como en el contrato existente. (C) kimun.lib.rdf.reason: (reason) | (reason {:profile :rdfs|:owlrl}) SDK, por defecto :owlrl. Exporta la sesión sin los calculados previos de owlrl (kimun.lib.rdf.turtle), llama reason, mapea cada tripleta deducida con kimun.lib.rdf.iri/iri->ref; la que no vuelve a una referencia de kimun se cuenta en :unmapped y no entra. Quita de la sesión viva todo lo :calculated cuyo :by empieza con "owlrl " y agrega lo nuevo con :how :calculated :by "owlrl <versión>", contexto kimun.reasoned; nada se escribe en kimun/*.clj. Devuelve {:engine :added :removed :unmapped :corrected-skipped}. Así lo que perdió su soporte desaparece en la corrida siguiente. Se corre a mano o por un hook; ninguna consulta lo dispara. (D) Correcciones: (correct! prop-id reason) | (correct! prop-id reason {:by a :to file}) declara con declare-add! (correction prop:<id> "<reason>") en kimun/corrections.clj por defecto, con ^{:by a :at <ahora> :reason reason}; la relación correction se declara en ese archivo con {:kind :annotation}. reason excluye de lo que agrega toda tripleta cuyo id de proposición resultante esté corregido (y la cuenta en :corrected-skipped). Errores: action/no-reason, action/unknown-proposal, action/not-calculated (solo se corrige lo :calculated). (E) Jerarquía por puntos: al cargar la sesión, para cada término con puntos en el nombre que es tipo (def-type, segundo argumento de type-of o B de rdf/type) se agrega (rdfs/subClassOf <T> <prefijo hasta el último punto>) con :how :calculated :by "kimun dotted-hierarchy", solo el padre inmediato (la transitividad la da owlrl o la regla de consulta). kimun.kernel.graph.types pierde ancestors-of y la parte por puntos de matches-term?; sus usos de hoy (kimun.kernel.graph.db, kimun.kernel.query.datalog, kimun.lib.declare.propositions, kimun.lib.typing.typing, kimun.lib.views.graph, kimun.lib.views.views; kimun.legacy.surface.docs se deja como está porque la retira otra tarea) pasan a una regla de consulta subclass* en kimun.kernel.query (cierre reflexivo y transitivo de rdfs/subClassOf sobre las proposiciones de la sesión, sin llamar a Python), de modo que «UI.view.dashboard aparece bajo UI.view» sigue igual. Las vistas {:hierarchy prefix} y :relation-ancestors usan esa regla. Las pruebas que dependían de ancestors-of se ajustan y el REPORT lo dice. (F) SHACL: def-type se expande al cargarse a (rdf/type T rdfs/Class) y a una forma T.shape: (rdf/type T.shape sh/NodeShape), (sh/targetClass T.shape T) y sh/property como término anónimo por huella (mecanismo de la tarea de vocabularios) con sh/path kimun/text (el texto de la parte anclada, que el compilador Turtle emite como "<texto>" solo para las anclas que son foco de alguna forma) y: :non-blank? -> sh/minLength 1 y sh/minCount 1; :min-length n -> sh/minLength n; :pattern p -> sh/pattern p; :kind k -> otra sh/property con sh/path kimun/kind y sh/hasValue "<k>". Las formas también se pueden escribir directo: (sh/NodeShape S {sh/targetClass C sh/property [{sh/path p sh/minCount 1 …}]}) se lee como la forma S con sus propiedades. (validate-shapes) | (validate-shapes shape-name) SDK exporta datos y formas, llama validate y devuelve {:engine :conforms :results [{:type "sh:ValidationResult" :focus <ref> :path <ref> :value :severity "sh:Violation"|"sh:Warning"|"sh:Info" :source-shape <ref> :constraint "sh:<Componente>" :message}]}. check-types y type-report pasan a devolver esos hallazgos (cambio de comportamiento a propósito; la paridad está suspendida, las pruebas se ajustan y el REPORT lo dice). (G) Rechazo por hook: en el sandbox de los hooks se expone (shape-violations ctx shape-name) que valida la sesión más el texto final de la escritura (ctx :subject y :text del evento :before-write) y devuelve los resultados de esa forma; un hook (def-hook … {:on #{:before-write} :effect :reject :run (fn [ctx] (when-let [v (seq (shape-violations ctx "TaskShape"))] {:reject (str (count v) " violaciones")}))}) rechaza; sin un hook así, una forma nunca rechaza. Prueba con un hook de ejemplo en un proyecto temporal. (H) Docs: nota fechada en el diseño §5.5 y §5.6; docs/v2/principios.md si nombra la jerarquía por puntos. FUERA: proyección de modelos de documento, SPARQL, propuestas de domainIncludes/rangeIncludes, persistir lo calculado, razonamiento DL.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-reason, rama feat/reason-shacl, desde main con las tareas del compilador Turtle y de nombres canónicos ya integradas. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Orden: (1) operaciones reason y validate del adaptador con pytest; (2) vocab.sh y capa de gramática; (3) regla subclass* y salida de la convención por puntos de graph.types, con declare anchors y (view-data {:hierarchy "UI"}) idénticos antes y después; (4) reason + correct! con prueba: (rdfs/domain p C) y (p x y) dan (rdf/type x C) calculado; al quitar el domain y volver a correr desaparece; al corregirlo no vuelve; (5) def-type como forma, validate-shapes, check-types con hallazgos y el hook de rechazo. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md). Evidencia en runs/subagents/2026-11-30-task-razonamiento-y-formas/: (reason) y (validate-shapes) sobre este repo, comparación de check-types antes y después, las pruebas de deducción y corrección y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; idéntico antes y después)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun '(reason)' y '(validate-shapes)' corren sobre este repo y su salida queda en la evidencia

## Done When

_Name the observable condition that makes the task complete._

(reason) agrega lo deducido por owlrl como :calculated y lo rehace en cada corrida, sin lo corregido; la jerarquía por puntos es rdfs:subClassOf calculado y graph.types no la conoce; def-type es una sh:NodeShape que pySHACL valida con hallazgos sh:ValidationResult; un hook adoptado puede rechazar por una forma y sin hook nada rechaza; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-razonamiento-y-formas/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

