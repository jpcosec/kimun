FILE:desk/tasks/task-ci-guarda-las-librerias-entre-corridas.md
---
sldb:
  by: agent
  at: '2026-12-25T01:32:18Z'
  authority: generated
  via: create_document
id: task-ci-guarda-las-librerias-entre-corridas
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/19-polylith.md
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

# CI guarda las librerías entre corridas

## Rationale

_Explain why this task exists or the business driver behind it._

Cada job de CI baja todas las librerías desde cero. El 2026-12-24 Maven Central respondió 429 y la corrida 51701681502 falló sin que el código tuviera culpa: no se pudo armar el classpath de poly, y en el job test un cliente no logró partir el servicio.

## Goal

_Describe the concrete result this task must produce._

Una corrida de CI con las mismas dependencias que la anterior no baja librerías.

## Scope

_State what is in scope and what is out of scope._

Dentro: .github/workflows/ci.yml y release.yml, y el mensaje del test clients-that-start-together-share-one-service. Fuera: cambiar dependencias o el código del cliente.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) actions/cache de ~/.m2/repository y ~/.gitlibs con clave por los deps.edn, bb.edn y versions.edn, y restauración parcial. 2) Un paso que baja las dependencias de los alias y projects que usan los tests antes de correrlos, con reintentos. 3) El test muestra la respuesta del cliente cuando falla.

## Validation

_List the checks required before this task can close._

- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

La corrida de CI de este commit queda en verde y guarda la caché, y la siguiente la restaura.

FILE:instruccion
Revisión en frío preflight de la tarea task-ci-guarda-las-librerias-entre-corridas. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
