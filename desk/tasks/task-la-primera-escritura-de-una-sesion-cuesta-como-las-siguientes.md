---
sldb:
  by: agent
  at: '2026-12-31T09:47:48Z'
  authority: generated
  via: save_document_payload
id: task-la-primera-escritura-de-una-sesion-cuesta-como-las-siguientes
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

# La primera escritura de una sesión cuesta como las siguientes

## Rationale

_Explain why this task exists or the business driver behind it._

La primera escritura tras abrir un proyecto toma unos 8 s de reloj con 13.826 proposiciones, contra 0,4 a 0,6 s las siguientes. Legos midió 3,1 s de CPU en bb con el grafo vacío, contra 0,11 s la segunda, una vez por grafo abierto y no por proceso. Medido el 2026-12-31: cerca de 4 s son armar en frío el grafo de declaraciones (3999 ms contra 216 ms tibio); el resto no está desglosado.

## Goal

_Describe the concrete result this task must produce._

La primera escritura reutiliza lo que la apertura ya evaluó, en vez de armar de nuevo el grafo de declaraciones.

## Scope

_State what is in scope and what is out of scope._

project-writer (sdk-decl-graph!), declaration y project-session. No cambia qué se valida al escribir ni las respuestas.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Perfilar por fase la primera escritura, en la JVM y en bb, con un grafo vacío y uno grande. 2. Ver si la apertura puede dejar listo el grafo de declaraciones y su caché de evaluación. 3. Un archivo cambiado entre abrir y escribir se vuelve a evaluar. Guion de legos: runs/medidas/2026-12-31-primera-orden/escritura.clj, rama primera-orden de legos. 4. Contar los procesos git: legos midió con 2a31ad34, en un proyecto de 3 proposiciones, 18 fijos por escritura (27 la primera) y 6 más que antes al abrir sin historia (de 1 a 7). Guion: rama subir-kimun de legos, runs/medidas/2026-12-31-kimun-2a31ad34/.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

La primera escritura evalúa solo el archivo que toca (contado, no por tiempo), con un test que falle antes; tiempos antes y después anotados en el commit.
