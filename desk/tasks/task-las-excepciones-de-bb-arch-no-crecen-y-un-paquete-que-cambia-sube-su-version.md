---
sldb:
  by: agent
  at: '2026-12-26T20:51:43Z'
  authority: generated
  via: create_document
id: task-las-excepciones-de-bb-arch-no-crecen-y-un-paquete-que-cambia-sube-su-version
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

# Las excepciones de bb arch no crecen y un paquete que cambia sube su versión

## Rationale

_Explain why this task exists or the business driver behind it._

JP pidió el 2026-12-26 estabilidad estructural en kimun, repartido con legos. Hoy bb arch acepta cualquier excepción nueva que alguien agregue a su lista, nada prueba que cada regla detecte lo que dice, y un paquete puede cambiar su :sha256 con la misma :version.

## Goal

_Describe the concrete result this task must produce._

La deuda de arquitectura solo baja, cada regla de bb arch tiene un caso que la rompe, y un paquete que cambia lo dice en su versión.

## Scope

_State what is in scope and what is out of scope._

Dentro: comparar las excepciones con las de la rama base; lista aparte, con razón, para lo que usan consumidores externos como legos, que sí puede crecer; un caso sembrado por regla; :version contra :sha256 de los paquetes respecto de la base; CI con la historia que la comparación necesita; documentación. Fuera: reglas nuevas de arquitectura.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Sacar las excepciones de consumidores externos a su lista. 2) Comparar contra la merge-base con origin/main, y contra el commit anterior cuando se corre en main. 3) Casos sembrados en carpeta temporal. 4) Comparar pkg.edn contra la base. 5) fetch-depth en CI.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Agregar una excepción interna hace fallar bb arch y agregar una externa con razón no; cada regla falla con su caso sembrado; cambiar un paquete sin subir :version falla; CI lo corre en PR y en main.
