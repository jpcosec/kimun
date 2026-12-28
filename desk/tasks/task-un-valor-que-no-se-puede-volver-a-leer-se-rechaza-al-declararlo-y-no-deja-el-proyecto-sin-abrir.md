---
sldb:
  by: agent
  at: '2026-12-28T03:47:44Z'
  authority: generated
  via: create_document
id: task-un-valor-que-no-se-puede-volver-a-leer-se-rechaza-al-declararlo-y-no-deja-el-proyecto-sin-abrir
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

# Un valor que no se puede volver a leer se rechaza al declararlo y no deja el proyecto sin abrir

## Rationale

_Explain why this task exists or the business driver behind it._

Una declaración como (nota "cosa" (keyword "con espacio")) se acepta y se guarda como texto EDN que no se puede leer. Al reiniciar el servicio todo comando falla con cli/unexpected «Map literal must contain an even number of forms» (salida 70), y sigue fallando aunque se corrija la declaración.

## Goal

_Describe the concrete result this task must produce._

Kimun rechaza al declarar un valor que no puede guardar y volver a leer, y un store con un valor ilegible se rehace desde los archivos sin perder actividades.

## Scope

_State what is in scope and what is out of scope._

Evaluación de declaraciones y lectores (rechazo del valor), datom-mapping y la apertura de sesión sobre un store ilegible, el catálogo de errores y sus tests. Fuera: cambiar el formato de almacenamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Punto único de comprobación donde se normaliza la proposición; el error nombra archivo, línea y valor. Un valor así que emite un lector es un hallazgo del documento. Al abrir, si lo persistido no se lee, se vuelve a derivar de los archivos conservando las actividades.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un keyword o símbolo con espacio, y un objeto sin forma EDN, dan error tipado con archivo y línea. Un store ya dañado abre tras corregir la declaración, con sus actividades. Tests en JVM. lint, arch y poly verdes.
