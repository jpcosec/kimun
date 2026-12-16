FILE:desk/tasks/task-generacion-por-miembros-de-una-clase-leida-generated-files-patron-ruta-fn-receta.md
---
sldb:
  by: agent
  at: '2026-12-15T20:10:21Z'
  authority: generated
  via: create_document
id: task-generacion-por-miembros-de-una-clase-leida-generated-files-patron-ruta-fn-receta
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

# Generación por miembros de una clase leída: (generated (files patrón) ruta-fn receta)

## Rationale

_Explain why this task exists or the business driver behind it._

tutor_apoe (spike apos) necesitó 315 literales (generated RUTA RECETA): list-files/read-file son stubs (declare.cljc:846-847) y (files …) no se expande al evaluar, así que un átomo nuevo no se genera ni lo detecta declare generate --check hasta agregar su línea a mano. Nota: desk/inbox/20261215-170114-unclear-generated-un-archivo-por-miembro-de-una-clase-le-da.md

## Goal

_Describe the concrete result this task must produce._

(generated (files patrón) ruta-fn receta): la expansión del patrón se resuelve después de las readings y un miembro nuevo aparece en generate y en --check sin tocar la declaración

## Scope

_State what is in scope and what is out of scope._

components/declare (macro generated + estado), components/ops declare generate/--check (expansión y manifiesto de huérfanos por patrón). Hallazgos secundarios de la misma nota, si encajan en el mismo corte: [clojure.string :as str] da declare/unknown-context en el sci de declaraciones; parse-long y Long/parseLong dan declare/unresolved; cada receta recibe (:propositions ask) completo (~2.5k) y el tope de 10s deja una receta mal indexada colgada hasta declare/timeout; models check acepta pero el roundtrip no es byte a byte (153/153 yaml-or-section-normalization)

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declare kimun.cli.declare kimun.cli.generate

## Done When

_Name the observable condition that makes the task complete._

Con (reading (files "desk/atoms/**/*.md") …) y una sola declaración (generated (files "desk/atoms/**/*.md") ruta-fn receta): generate escribe un .md por miembro, --check detecta un miembro nuevo como huérfano/saltante sin editar la declaración, y un miembro borrado no deja archivo generado silencioso; bb lint y bb test verdes

FILE:instruccion
Cold-bundle de la tarea task-generacion-por-miembros-de-una-clase-leida-generated-files-patron-ruta-fn-receta: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.declare kimun.cli.declare kimun.cli.generate

