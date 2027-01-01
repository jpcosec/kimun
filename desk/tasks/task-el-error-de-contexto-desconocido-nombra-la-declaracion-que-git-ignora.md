---
sldb:
  by: agent
  at: '2027-01-01T22:08:30Z'
  authority: generated
  via: create_document
id: task-el-error-de-contexto-desconocido-nombra-la-declaracion-que-git-ignora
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

# El error de contexto desconocido nombra la declaración que git ignora

## Rationale

_Explain why this task exists or the business driver behind it._

legos informó (2026-12-31) que si .gitignore tapa kimun/packages esos paquetes no cargan, y el error solo dice que el contexto requerido no está definido. doctor ya marca las declaraciones ignoradas (include/ignored-declaration), pero quien ve el error no llega a eso.

## Goal

_Describe the concrete result this task must produce._

Cuando el contexto que falta lo define un archivo de kimun/ que git ignora y que no está marcado en :generated, el error nombra ese archivo y dice cómo arreglarlo.

## Scope

_State what is in scope and what is out of scope._

Solo el mensaje y los datos de :declare/unknown-context. No cambia qué archivos se leen. Fuera: leer archivos ignorados.

## Implementation Path

_Outline the expected implementation route or affected surface._

La comprobación ya existe en check-ignored de components/doctor; reutilizarla desde donde se arma el proyecto, sin que declaration dependa de git y sin costo cuando no hay error.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Con un paquete de kimun/packages tapado por .gitignore, abrir el proyecto da un error que nombra el archivo ignorado y la corrección; un test falla antes. Sin archivos ignorados, el mensaje es el de hoy.
