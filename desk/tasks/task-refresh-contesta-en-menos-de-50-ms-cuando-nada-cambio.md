---
sldb:
  by: agent
  at: '2026-12-30T10:12:14Z'
  authority: generated
  via: create_document
id: task-refresh-contesta-en-menos-de-50-ms-cuando-nada-cambio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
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

# refresh! contesta en menos de 50 ms cuando nada cambió

## Rationale

_Explain why this task exists or the business driver behind it._

legos se pone al día antes de cada pregunta y casi siempre nada cambió: refresh! tarda 0,45 a 0,73 s (medida suya, 2026-12-30). Perfilado en bb con 70 archivos en una carpeta externa: mediana 215 ms, 150 en watermark/compute y 64 en repo-files, que lanzan unos 15 procesos git de 10 a 20 ms cada uno; leer y comparar es casi nada.

## Goal

_Describe the concrete result this task must produce._

Sin cambios, refresh! no lanza git ni relee contenido: menos de 50 ms con 12 a 70 archivos. Con un archivo editado, menos de 300 ms.

## Scope

_State what is in scope and what is out of scope._

refresh! del SDK (components/project-session, watermark, workspace, include). La respuesta y los hechos que deja son los mismos de hoy. No cambia reload! ni el servicio residente.

## Implementation Path

_Outline the expected implementation route or affected surface._

Comparar primero fecha, tamaño y ctime de lo que la sesión vio (proyecto, declaraciones, lock, include, reglas de ignorados y carpetas :sources) recorriendo el disco sin git, como hace stat-signature de workspace. Iguales: contestar sin cambios. Distintos: seguir el camino de hoy, limitado a lo que difiere.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test cuenta los procesos git de un refresh! sin cambios: cero. Archivo nuevo, editado, borrado, ignorado y regla de ignorados cambiada siguen viéndose, en el proyecto y en una carpeta externa. Medida antes y después con scripts en el reporte.
