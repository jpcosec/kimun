FILE:desk/tasks/task-la-huella-de-las-fuentes-sale-de-session-a-un-componente-watermark.md
---
sldb:
  by: agent
  at: '2026-12-24T20:51:37Z'
  authority: generated
  via: create_document
id: task-la-huella-de-las-fuentes-sale-de-session-a-un-componente-watermark
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-database-datomic.md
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

# La huella de las fuentes sale de session a un componente watermark

## Rationale

_Explain why this task exists or the business driver behind it._

session/engine.cljc junta dos cosas: el cálculo de qué fuentes cambiaron y el motor de datos (EngineStore, memoria y Datalevin). El motor se reemplaza por Datomic y se borra; la huella se queda. Separarla antes evita rehacerla durante ese cambio.

## Goal

_Describe the concrete result this task must produce._

Existe components/watermark, dueño del cálculo de la huella, de la comparación entre dos huellas y del registro PROV; components/session/src/kimun/session/engine.cljc queda solo con el motor de datos.

## Scope

_State what is in scope and what is out of scope._

Dentro: mover de components/session/src/kimun/session/engine.cljc a components/watermark los vars engine-schema-version, clean-rel, decl-fingerprint, compute-watermark, diff-watermarks y prov-activity, con sus tests, y actualizar a quienes los usan (project-session, detector, journal, session). Fuera: Datomic, el protocolo EngineStore, los motores, el formato de la huella guardada, y las funciones clean-rel y decl-fingerprint propias de detector y source-reading, que son otras.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Crear components/watermark con deps.edn, src/kimun/watermark/core.cljc e interface.cljc (compute, diff, prov-activity, schema-version, con docstring). 2) Mover el código sin cambiarlo. 3) Cambiar las llamadas en components/project-session/src/kimun/project_session/core.cljc, components/detector/src/kimun/detector/detector.cljc y components/journal/src/kimun/journal/core.cljc, y engine.cljc para que use la interface nueva si aún necesita algo. 4) Quitar compute-watermark, diff-watermarks y prov-activity de components/session/src/kimun/session/interface/engine.cljc, sin alias. 5) Mover los tests de esas funciones desde components/session/test/kimun/session/engine_test.cljc. 6) Registrar el componente donde se listan los bricks: deps.edn de la raíz, projects/*/deps.edn que lo necesiten y :paths de bb.edn. 7) Corregir las citas en docs y docstrings que nombren el lugar anterior.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh kimun.watermark kimun.session kimun.project-session kimun.detector kimun.journal
- ON=bb PARTS=1 scripts/test_jvm.sh kimun.watermark kimun.session kimun.project-session kimun.detector kimun.journal
- bb test-python

## Done When

_Name the observable condition that makes the task complete._

grep de compute-watermark, diff-watermarks, prov-activity y decl-fingerprint en components/session no da resultados; ningún brick define alias de los nombres viejos; las validaciones pasan; y un proyecto con una huella ya guardada se abre sin reconstruirse, porque el valor de schema-version y el contenido de la huella no cambian.

FILE:instruccion
Revisión en frío preflight de la tarea task-la-huella-de-las-fuentes-sale-de-session-a-un-componente-watermark. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
