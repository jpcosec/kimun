---
sldb:
  by: agent
  at: '2026-12-26T06:24:55Z'
  authority: generated
  via: create_document
id: task-escribir-por-un-enlace-no-lo-reemplaza-ni-copia-su-destino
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

# Escribir por un enlace no lo reemplaza ni copia su destino

## Rationale

_Explain why this task exists or the business driver behind it._

En la cuarta prueba de uso (2026-12-26) una escritura rechazada por path/forbidden sobre un enlace simbólico a .git/config dejó en su lugar un archivo normal con el contenido de .git/config, credencial de la URL remota incluida. grep, search y git add lo ven, e history list no registra nada. Pasa también con save-blocks!, kimun_eval_write, POST /api/eval y con enlaces hacia fuera del proyecto. Reproducido aparte. La causa está en kimun.journal.core: el embudo lee por el enlace la foto de antes y, al fallar, restore-snapshot! la escribe con un move que reemplaza el enlace.

## Goal

_Describe the concrete result this task must produce._

Una escritura rechazada deja el árbol exactamente como estaba, y ninguna escritura convierte un enlace simbólico en un archivo.

## Scope

_State what is in scope and what is out of scope._

Dentro: el embudo de escrituras (journal), versioned-write, revertir y recuperar escrituras interrumpidas, sus tests y docs/v2/06. Fuera: la regla de qué enlaces se pueden leer.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Tests que fallen hoy: escritura rechazada por enlace a .git, a .kimun y a fuera del proyecto, por write-file!, save-blocks! y en una escritura de varios archivos. 2) Un enlace prohibido se rechaza antes de tomar la foto, y nada de su destino se guarda en el diario ni en las escrituras pendientes. 3) Deshacer solo toca los archivos que esa escritura cambió. 4) Escribir por un enlace permitido cambia su destino y el enlace sigue siendo enlace; revertir también.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tras cada escritura rechazada, git status y el tipo de cada archivo son los de antes, y el contenido de .git no aparece en el árbol, en el diario ni en las escrituras pendientes; escribir y revertir por un enlace interno conserva el enlace.
