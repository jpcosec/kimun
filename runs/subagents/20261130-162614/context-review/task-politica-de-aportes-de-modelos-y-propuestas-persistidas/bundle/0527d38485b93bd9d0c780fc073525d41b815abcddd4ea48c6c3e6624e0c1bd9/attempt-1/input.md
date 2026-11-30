FILE:desk/tasks/task-politica-de-aportes-de-modelos-y-propuestas-persistidas.md
---
sldb:
  by: agent
  at: '2026-11-30T16:25:09Z'
  authority: generated
  via: save_document_payload
id: task-politica-de-aportes-de-modelos-y-propuestas-persistidas
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Politica de aportes de modelos y propuestas persistidas

## Rationale

_Explain why this task exists or the business driver behind it._

Principio 1 del dueño y respuesta 9 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): los System One (Jev, Clef, Clairic) y los LLM serán actores principales; son autores con versión, :why y probabilidad; una política declarada como hook decide si un aporte se acepta solo, queda como propuesta o se descarta; aceptar, descartar y reemplazar quedan como datos de aprendizaje, y el sistema aprende de las correcciones sin una persona para cada cosa pequeña. Deuda anotada de la tarea D: las propuestas pendientes viven solo en la sesión y reload! las pierde. Esta tarea pone el mecanismo; ninguna llamada real a un modelo.

## Goal

_Describe the concrete result this task must produce._

Un aporte de un modelo ({:r :a :b :by "<modelo> <versión>" :why :probability}) entra por una operación del SDK, una política declarada como hook de Acción decide :accept, :propose o :discard (por ejemplo por umbrales), las propuestas pendientes y todas las decisiones (aceptar, descartar, reemplazar, aceptado solo, descartado solo) se persisten en un registro versionado que sobrevive a reload! y sirve como datos de aprendizaje, y hay un puerto con un adaptador falso para System One/LLM.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Aporte: mapa {:r :a :b :by :why :probability} con :by = "<nombre del modelo> <versión>" (string no vacío con al menos un espacio), :why string no vacío, :probability número en [0, 1]; :r tiene que ser una relación declarada como cualquier proposición. Inválido -> action/bad-contribution con el campo. Las propuestas de hoy (hooks :propose) ganan :probability opcional y :author-kind :hook; las de un aporte llevan :author-kind :model. (B) Política: kimun.kernel.action.hooks admite el evento :contribution y el efecto :decide (con :scope :calculate). Un hook {:on #{:contribution} :effect :decide :run (fn [ctx] …)} recibe ctx {:event :contribution :subject <aporte> :db-summary} y responde {:decision :accept|:propose|:discard :reason s}; otra forma -> action/bad-result. Cero hooks :decide -> la decisión es :propose (nadie acepta solo por omisión). Más de uno -> action/ambiguous-policy al cargar la sesión. Un :when que no responde -> :propose. La decisión lleva :decided-by "hook <nombre> (declared by <autor>)". (C) Operaciones del SDK en kimun.ops.sdk (con sus entradas en sdk-catalog-entries): (contribute! aporte) -> corre la política y aplica: :accept = declare-add! de (r a b) en kimun/contributions.clj (por defecto; opción :to) con ^{:by <:by del aporte> :at <ahora> :reason <why> :probability p}, por los hooks :before-write; :propose = queda pendiente; :discard = no entra al grafo. Devuelve {:id :decision :reason :decided-by}. Las de hoy cambian: (proposals) lee pendientes del registro (sobreviven a reload!) y muestra :probability y :author-kind; (accept-proposal id …) y (dismiss-proposal id reason …) escriben su evento; nueva (replace-proposal id {:r :a :b} reason) | con {:by a :to file} = la persona corrige: declara la versión corregida (como accept-proposal) y deja el evento :replaced con :replacement. Nueva (contribution-log) | (contribution-log {:by "<modelo>"}) -> todos los eventos en orden, para aprendizaje. Todo lo que escribe respeta --read-only. (D) Registro: kimun/contributions.edn, un vector EDN de eventos en orden de llegada, cada uno {:event :proposed|:auto-accepted|:auto-discarded|:accepted|:dismissed|:replaced :id :r :a :b :context :by :why :probability :author-kind :at "<ISO-8601 UTC>" :decided-by :reason :replacement}, sin claves nil. :id es el id de la proposición (r a b) como hoy. Se escribe completo y atómico con kimun.kernel.projection.write/save! (impreso determinista: un evento por línea, claves ordenadas), pasando por los hooks :before-write. Las propuestas de los hooks :propose de (react) también se registran ahí, con lo que la deuda de la tarea D se cierra. Pendiente = un :proposed sin un evento posterior :accepted, :dismissed o :replaced del mismo :id. Archivo ilegible -> action/bad-log con la línea, y la sesión carga igual sin propuestas. (E) Puerto: kimun.kernel.ports.contributor define el protocolo Contributor con (contribute [this request]) -> secuencia de aportes, request = {:task :choice|:noul|:score :question s :options [...] :state {...}}. Adaptador falso kimun.ops.contrib/stub-contributor que devuelve aportes fijos leídos de un .edn que recibe (para pruebas y demos); (ask-contributor! name request) SDK corre el contributor registrado con ese nombre y pasa cada aporte por contribute!. Sin HTTP, sin credenciales, sin ningún cliente de red en el código nuevo. (F) Docs: nota fechada en el diseño §5.9 (mecanismo listo, adaptador real pendiente); principios no cambian. FUERA: llamar a Jev/TypeSafe u otro LLM real, permisos por proyecto para mandar contenido afuera, aprender umbrales automáticamente, la cara web.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree: el que crea `deskops dispatch start executor` desde main, con su rama . Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter $HOME/bin/memcap 3 bb …`; Playwright sin flock. Orden: (1) evento :contribution y efecto :decide en kimun.kernel.action.hooks con pruebas (test/kimun/kernel/action/); (2) registro kimun/contributions.edn y migración de proposals/accept/dismiss a él, con prueba de que sobreviven a reload!; (3) contribute!, replace-proposal, contribution-log; (4) puerto y stub con una política de umbrales de ejemplo en un proyecto temporal (p ≥ 0.9 :accept, p ≥ 0.5 :propose, si no :discard) y prueba de los tres caminos. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md: sci evalúa en el ns actual). Evidencia en runs/subagents/2026-11-30-task-aportes-de-modelos/: el contribution-log de la prueba de umbrales, prueba de reload! y las salidas de las validaciones. REPORT.md lo escribe el coordinador. NOTA DE HOST (2026-12-01): <checkout principal> es el checkout de main del repo en la maquina donde corre la tarea; ninguna ruta depende de una maquina. memcap esta en $HOME/bin/memcap en ambas maquinas. Despacho: la tarea se ejecuta con `deskops dispatch start executor`, que crea el worktree y la rama; no se crea otro a mano. Aislamiento de namespaces de sci: basta con que la suite completa corra en un solo proceso (bb test), que ya mezcla todos los namespaces. ACLARACIONES (2026-12-01): (1) Una relacion esta declarada si aparece en kimun.kernel.graph.db/relations de la sesion (incluye las de vocabularios cargados); si no, el aporte es action/bad-result. (2) La politica ambigua se detecta al evaluar las declaraciones en lib.session/load-sources! (carga y recarga de sesion). (3) :context de un evento es el contexto (ns) de la proposicion afectada. (4) Firma: (replace-proposal id {:r :a :b} reason) y (replace-proposal id {:r :a :b} reason {:by a :to file}); el cuarto argumento es opcional y combina :by y :to. (5) Si se propone dos veces el mismo (r a b) en el mismo contexto, el id es el mismo y no se duplica: el segundo aporte se agrega como evento en kimun/contributions.edn y la propuesta conserva su primer autor. (6) La fecha de la NOTA DE HOST no cambia nada del encargo; rige el resto del texto. (7) Un aporte sin probabilidad omite la clave :probability (nunca nil ni un valor inventado). (8) :when es la condicion Datalog del hook de politica, la misma forma y semantica que :when de def-hook (kimun.kernel.action.hooks); si la consulta falla o no responde, el aporte queda :propose. (9) El evento :replaced lleva :replacement = el id de la proposicion nueva, y la nueva queda con :by, :why y :probability de quien reemplaza. Donde las ACLARACIONES contradigan otra parte de la tarea, mandan las ACLARACIONES.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- ! grep -rnE 'http-client|httpkit.client|java.net.http|clj-http' src/kimun/ops/contrib.cljc src/kimun/kernel/ports/contributor.cljc

## Done When

_Name the observable condition that makes the task complete._

Un aporte de modelo entra por contribute!, una política declarada como hook decide :accept/:propose/:discard, las propuestas y todas las decisiones quedan en kimun/contributions.edn y sobreviven a reload!, replace-proposal y contribution-log existen, y el puerto Contributor tiene un adaptador falso sin red; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-aportes-de-modelos/.

FILE:instruccion
Cold-bundle de la tarea task-politica-de-aportes-de-modelos-y-propuestas-persistidas: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- ! grep -rnE 'http-client|httpkit.client|java.net.http|clj-http' src/kimun/ops/contrib.cljc src/kimun/kernel/ports/contributor.cljc

