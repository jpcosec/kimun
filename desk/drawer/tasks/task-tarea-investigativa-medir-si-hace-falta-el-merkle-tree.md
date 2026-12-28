---
sldb:
  by: agent
  at: '2026-12-28T05:43:26Z'
  authority: generated
  via: create_document
id: task-tarea-investigativa-medir-si-hace-falta-el-merkle-tree
status: deferred
summary: ''
tags:
- source:inbox
current_node: ''
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Tarea investigativa: medir si hace falta el Merkle tree

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261228-024209-suggestion-tarea-investigativa-medir-si-hace-falta-el-merkle-tree.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261228-024209-suggestion-tarea-investigativa-medir-si-hace-falta-el-merkle-tree.md`.

## Scope

_State what is in scope and what is out of scope._

**Es una tarea investigativa: se cierra con una respuesta medida, no con código.**

Origen: JP, 2026-12-28: «ahora con lo del grafo y datomic/sparqul y wea; será necesario el merkle tree?». Pidió dejarla en el drawer.

**Preguntas.** 1) ¿El árbol actual (`kimun.kernel.merkle`, usado en workspace y watermark) aporta algo sobre comparar las listas de archivos? 2) ¿D8 de `desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md` necesita guardar un árbol por revisión, o basta con huella por archivo y por pedazo anclado, más el commit de git? Ver también «Merkle y granularidad» en `kimun-spec-grafo-contextual.md`.

**Hipótesis, sin medir.** El servicio igual recorre todos los archivos y ya tiene en memoria el estado de cada uno, así que el árbol no evita trabajo. Git ya comparte lo que no cambia entre commits. Datomic guarda la historia del grafo, pero no ve el disco. Las huellas por archivo y por ancla no están en duda.

**Qué medir.** En un repo grande: recorrer, armar el árbol y comparar, contra comparar las listas. Para D8: comparar dos revisiones de documentos largos con y sin árbol, y el espacio que ocupa cada opción.

**Lista cuando** hay un informe con las medidas y una recomendación para cada pregunta, y la decisión de JP sobre D8 está anotada en el plan. Fuera: cambiar código o el plan. Si el árbol actual sobra, sacarlo es otra tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
