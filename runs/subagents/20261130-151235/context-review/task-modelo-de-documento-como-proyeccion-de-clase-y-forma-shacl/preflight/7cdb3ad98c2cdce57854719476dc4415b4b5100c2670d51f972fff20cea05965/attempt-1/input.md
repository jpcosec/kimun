FILE:desk/tasks/task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl.md
---
sldb:
  by: agent
  at: '2026-11-30T15:12:30Z'
  authority: generated
  via: create_document
id: task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-razonamiento-owl-rl-y-formas-shacl-por-el-adaptador
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Modelo de documento como proyeccion de clase y forma SHACL

## Rationale

_Explain why this task exists or the business driver behind it._

Respuesta del dueño 8 (docs/v2/drafts/decisiones-pendientes.md, «Respuestas con los principios del dueño»): un modelo de documento se proyecta contra la clase más su forma SHACL, que dice qué campos son obligatorios. Es la pieza que falta para retirar kimun.legacy (respuesta 12) y para el criterio de listo del dueño: kimun como núcleo de sldb que ingiere deskops. Diseño: docs/v2/drafts/diseno-modelo-semantico-del-grafo.md §5.8; compiladores deterministas (mismos bytes, reglas dichas, comprobación de vuelta) en la misma sección de decisiones.

## Goal

_Describe the concrete result this task must produce._

Un modelo de documento se declara como clase + sh:NodeShape + reglas de proyección; sus campos salen de sh:property; leer un documento con modelo da proposiciones :observed con las propiedades de la clase; escribirlo pasa por kimun.kernel.projection.write con un compilador determinista Clojure -> Markdown que se comprueba de vuelta; el primer caso son los modelos de tarea y de revisión de deskops con nombres estándar donde calzan.

## Scope

_State what is in scope and what is out of scope._

DENTRO. (A) Forma (def-projection <Nombre> "<doc>" {:class C :shape S :template "<plantilla>" :fields {<path> {:title "<título de sección>" :placement :frontmatter|:section|:title :key "<clave yaml o nombre del marcador>"}}}) en kimun/*.clj, registrada en kimun.kernel.graph.db como los demás descriptores (con :how/:by). La plantilla usa la sintaxis de marcadores ⸢…⸥ que ya leen kimun.lib.models.marker y kimun.lib.models.render (la de las plantillas de deskops), y fija el orden y los títulos. Un campo de la proyección sin sh:property en la forma, o una sh:property con minCount ≥ 1 sin lugar en la proyección -> :projection/field-mismatch al cargar. (B) Campos desde la forma (kimun.lib.models.projection, nuevo): cada sh:property es un campo; nombre = nombre local de sh:path; obligatorio = sh:minCount ≥ 1; único = sh:maxCount 1, si no lista; tipo = sh:datatype (los 14 xsd de kimun.kernel.graph.literal) o sh:in (lista de valores, que pueden ser conceptos skos) o sh:class (un nodo). De ahí se construye el descriptor que kimun.lib.models.extract/render ya entienden; la proyección declara sus reglas en (projection-rules <Nombre>) con {:rules [...] :conserves [...] :lost [...] :check :roundtrip}, igual que export-check. (C) Leer: (isa (files "<glob>") <Clase>) liga archivos a la clase (relation isa en el contexto de la proyección). Al cargar la sesión, cada archivo ligado se lee con su proyección y produce, por campo con valor, (<sh:path> (at "<archivo>") <valor>) con :how :observed :by "projection <Nombre>", más (rdf/type (at "<archivo>") <Clase>); valores de lista son una proposición por elemento; referencias a otros documentos (depends_on) son nodos at: del archivo de destino cuando existe, si no el literal. Un archivo que no se deja leer da un hallazgo :projection/unreadable en (projection-report), no rompe la carga. (projection-report) | (projection-report Nombre) SDK -> {:files n :read n :findings [...]} y la validación SHACL de lo leído (validate-shapes de la tarea anterior). (D) Escribir: (write-projection! path {<campo> valor …}) | con {:expected-hash h :base texto} SDK: lee el documento actual, aplica los campos, renderiza con el compilador determinista Clojure -> Markdown (kimun.lib.models.projection/render: mismos bytes con la misma entrada) y guarda con kimun.kernel.projection.write/save! por los hooks :before-write; respeta --read-only; errores :projection/unknown-field, :projection/bad-value (tipo o sh:in), :authoring/conflict. Ida y vuelta: render -> leer -> mismas proposiciones (prueba de propiedad sobre los campos de cada proyección). (E) Primer caso, deskops: kimun/desk.clj de este repo declara las clases desk/Task (y sus subclases desk/TaskCode, desk/TaskDocs, desk/TaskDebug, desk/TaskRefactor, desk/TaskDecision, desk/TaskAggregate, desk/TaskExternal con rdfs/subClassOf) y desk/Review, sus formas desk/TaskShape y desk/ReviewShape y sus proyecciones TaskDoc y ReviewDoc, leyendo los campos y plantillas de /home/jp/proyectos/SLDB_1/deskops/deskops/models/task.py, task_types.py y review.py (y base.py para los campos heredados). Nombres estándar donde calzan: title -> dcterms/title; autor de una revisión -> prov/wasAttributedTo; fechas -> dcterms/created; depends_on -> dcterms/requires; status -> un skos/Concept del esquema desk/TaskStatus (los valores de status que admite deskops); summary -> dcterms/abstract; why, goal, scope, implementation_path, done_when, validation y el resto -> relaciones desk/<campo> con {:kind :datatype}. Con los canónicos de vocab.canon donde existan (title, created). Ligado: (isa (files "desk/tasks/task-*.md") desk/Task) y (isa (files "desk/reviews/**/*.md") desk/Review). (F) Medida de éxito sobre este repo: todos los desk/tasks/task-*.md y desk/reviews/**/*.md se leen; cero violaciones SHACL o las que haya, listadas y explicadas; para cada archivo, render de lo leído da los bytes del archivo, o la diferencia exacta se lista como pérdida por categoría (por ejemplo el bloque sldb: del frontmatter que escribe deskops); nunca se escribe sobre desk/ en esta tarea (las escrituras de prueba van a un directorio temporal). (G) Docs: nota fechada en el diseño §5.8. FUERA: retirar kimun.legacy o cambiar la CLI de models/docs/fields (tarea siguiente), ingerir toda la desk de deskops (pills, atoms, routines), def-plugin con :ontology, cambiar deskops.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree nuevo /home/jp/proyectos/kimun-projection, rama feat/doc-projection, desde main con la tarea de razonamiento y formas ya integrada. Comandos: todo bb y bin/kimun como `flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter KIMUN_SEMANTIC_PYTHON=/home/jp/proyectos/kimun/adapters/semantic/.venv/bin/python $HOME/bin/memcap 3 bb …`; Playwright sin flock. Orden: (1) campos desde la forma y def-projection con pruebas sobre una clase de prueba en test/fixtures/projection/; (2) render determinista y la prueba de ida y vuelta; (3) lectura por isa files y projection-report; (4) write-projection! con conflicto y hooks; (5) kimun/desk.clj y la medida sobre desk/. Ejecutar los namespaces nuevos junto con unos veinte más antes de reportar (AGENTS.md). Evidencia en runs/subagents/2026-11-30-task-proyeccion-de-documentos/: projection-report.edn de este repo, la lista de pérdidas por archivo, y las salidas de las validaciones. REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock $HOME/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 diferencias)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)
- adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests (todos pasan)
- bin/kimun '(projection-report)' lee todos los desk/tasks/task-*.md y desk/reviews/**/*.md de este repo

## Done When

_Name the observable condition that makes the task complete._

Un modelo de documento es clase + forma + proyección declaradas en Clojure; leer da proposiciones :observed y escribir pasa por projection.write con un render determinista comprobado de vuelta; las tareas y revisiones de la desk de este repo se leen con desk/Task y desk/Review con nombres estándar, y sus pérdidas están listadas; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-proyeccion-de-documentos/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-modelo-de-documento-como-proyeccion-de-clase-y-forma-shacl: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

