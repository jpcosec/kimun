---
sldb:
  by: agent
  at: '2026-12-26T18:15:40Z'
  authority: generated
  via: create_document
id: task-volver-a-un-valor-anterior-con-replaces-se-conserva-al-releer-los-archivos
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

# Volver a un valor anterior con :replaces se conserva al releer los archivos

## Rationale

_Explain why this task exists or the business driver behind it._

Hallazgo de legos, reproducido el 2026-12-26: (fase t1 abierta), luego haciendo que la reemplaza, luego abierta que reemplaza a haciendo. En la sesión queda abierta; al releer el archivo queda haciendo. La lectura junta todas las apariciones de una proposición en la primera, así que la línea 5 recibe un número de revisión menor que la 4.

## Goal

_Describe the concrete result this task must produce._

Leer los archivos da la misma vigencia que haberlos escrito: manda el orden en que están las declaraciones.

## Scope

_State what is in scope and what is out of scope._

Dentro: el orden de las revisiones al leer declaraciones, en apertura, sincronización y base guardada; ida y vuelta repetida; máquinas de estados y undo. Fuera: el orden entre archivos distintos más allá de documentar cuál es.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle con la secuencia, sobre archivos. 2) Que las repeticiones lleguen a la base en el orden de las declaraciones y no pegadas a la primera aparición. 3) Comprobar support/replaced-ids, scxml y SHACL sobre lo releído y sobre la base reabierta.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Las secuencias ida-vuelta e ida-vuelta-ida dejan vigente el último valor escrito en la sesión que escribe, tras reload!, en una sesión nueva y al reabrir la base.
