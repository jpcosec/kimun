FILE:desk/tasks/task-declaraciones-generadas-que-git-ignora-decidir-como-las-lee-kimun-y-documentarlo.md
---
sldb:
  by: agent
  at: '2026-12-24T15:01:41Z'
  authority: generated
  via: save_document_payload
id: task-declaraciones-generadas-que-git-ignora-decidir-como-las-lee-kimun-y-documentarlo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261218-072036-unclear-c-mo-lee-kimun-algo-generado-que-git-ignora-lo-extra-do-del-c-digo.md@73df0ca8
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Declaraciones generadas que git ignora: decidir cómo las lee kimun y documentarlo

## Rationale

_Explain why this task exists or the business driver behind it._

specIR pregunta: file-scope (components/runtime/src/kimun/runtime/workspace.cljc:35) dice que los readers solo ven git ls-files, así que un archivo de declaraciones bajo kimun/ que git ignora (p. ej. kimun/specir/extraido.clj, escrito por una pasada de extracción) no existe para ellos. Lo extraído del código se recalcula y no debe versionarse; mientras no se sepa la forma prevista, specIR no mueve lo extraído fuera de git.

## Goal

_Describe the concrete result this task must produce._

Una sola regla, explícita (decisión de JP, 2026-12-24): kimun lee un archivo que git ignora solo si kimun.include.edn lo marca en :generated, sea una declaración bajo kimun/ o un archivo que lee un (reading …); lo demás que git ignora no se lee y doctor lo informa. La entrada se quita cuando deja de hacer falta, y doctor avisa cuando un glob ya no casa con nada. Documentado en docs/v2/13-include.md.

## Scope

_State what is in scope and what is out of scope._

components/include (config.cljc: la clave :generated; core.cljc: visible-files y generated-files; interface); los lugares que listan declaraciones (project-session, declaration-files, document-editor, workspace-io) y los que listan candidatos de los lectores (project-session, declaration-files, workspace-io); components/workspace (file-scope y ensure-decl-graph!); components/doctor (check-include); sus tests; docs/v2/13-include.md. Fuera de alcance: quién escribe lo generado, y (generated PATH RECIPE), que no cambia.

## Implementation Path

_Outline the expected implementation route or affected surface._

Hoy no coinciden: las declaraciones se listan del disco, así que un kimun/*.clj ignorado se carga sin avisar, y los lectores listan con git, así que nunca ven lo ignorado. 1) :generated es un vector de globs, los mismos de :documents, relativos a la raíz del proyecto; vacío si falta; otra forma da :include/invalid. 2) include/visible-files [root rels] quita de rels lo que git ignora (git check-ignore, que no cuenta lo versionado) y ningún glob de :generated casa; fuera de git no quita nada. La usan los que listan kimun/**/*.clj. 3) include/generated-files [root] da los archivos ignorados que casan con :generated; se suman a la lista de git de los lectores; sin la clave no llama a git. 4) En workspace, file-scope deja de descartar las rutas ignoradas que pueden contener algo de :generated, y ensure-decl-graph! no carga un archivo oculto y rehace el grafo si cambia kimun.include.edn. 5) doctor: include/ignored-declaration (:repairable) por cada kimun/*.clj ignorado y sin marcar, exista o no kimun.include.edn; include/generated-unused (:expected) por cada glob que no casa con ningún archivo ignorado. Tests con repos git temporales.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.include kimun.workspace kimun.project-session kimun.declaration-files kimun.document-editor kimun.doctor
- bb test kimun.cli.include

## Done When

_Name the observable condition that makes the task complete._

Con el archivo marcado en :generated, kimun lo lee por las declaraciones y por los lectores; sin marcar, no lo lee y doctor lo dice; test de cada caso; docs/v2/13 lo explica; todas las líneas de Validation en verde.

FILE:instruccion
Cold-bundle de la tarea task-declaraciones-generadas-que-git-ignora-decidir-como-las-lee-kimun-y-documentarlo: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
