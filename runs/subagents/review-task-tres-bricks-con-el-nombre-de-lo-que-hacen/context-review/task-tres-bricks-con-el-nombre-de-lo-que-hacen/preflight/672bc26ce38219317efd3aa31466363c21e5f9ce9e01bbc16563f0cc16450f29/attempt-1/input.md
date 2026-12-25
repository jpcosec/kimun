FILE:desk/tasks/task-tres-bricks-con-el-nombre-de-lo-que-hacen.md
---
sldb:
  by: agent
  at: '2026-12-25T09:06:48Z'
  authority: generated
  via: create_document
id: task-tres-bricks-con-el-nombre-de-lo-que-hacen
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

# Tres bricks con el nombre de lo que hacen

## Rationale

_Explain why this task exists or the business driver behind it._

Tres nombres de bricks dicen otra cosa. base choca con lo que Polylith llama base, y es el núcleo de datos comunes (canon, errores, merkle, referencias, esquemas). projection escribe archivos con versión, candado y mezcla, mientras que una proyección en kimun es el modelo de un documento. query no consulta: traduce el grafo a datos de Datomic. Lo señaló la auditoría del 2026-12-25.

## Goal

_Describe the concrete result this task must produce._

base pasa a kernel, projection a versioned-write y query a datom-mapping, sin ningún cambio de comportamiento.

## Scope

_State what is in scope and what is out of scope._

Dentro: directorios, namespaces, deps y projects de esos tres componentes, y toda mención en código, scripts, declaraciones y docs vigentes. Fuera: funciones, formatos guardados, comandos, def-projection y el vocabulario de proyecciones, renombrar otros bricks, runs, desk y drafts.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Script mecánico que mueve los directorios y reemplaza solo nombres completos de namespace, ruta y dependencia. 2) Revisar a mano las menciones sueltas en docs y docstrings. 3) Comprobar que el diff no tiene más que nombres. 4) Suite completa.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

No queda ninguna mención a los nombres viejos como brick en código ni docs vigentes; poly check, bb lint, bb arch y la suite completa en verde.

FILE:instruccion
Revisión en frío preflight de la tarea task-tres-bricks-con-el-nombre-de-lo-que-hacen. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
