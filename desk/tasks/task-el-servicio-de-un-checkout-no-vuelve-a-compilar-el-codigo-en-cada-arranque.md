---
sldb:
  by: agent
  at: '2026-12-28T12:09:22Z'
  authority: generated
  via: create_document
id: task-el-servicio-de-un-checkout-no-vuelve-a-compilar-el-codigo-en-cada-arranque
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

# El servicio de un checkout no vuelve a compilar el código en cada arranque

## Rationale

_Explain why this task exists or the business driver behind it._

Medido el 2026-12-28 en un clon de deskops con la base ya escrita: el primer comando tras arrancar tarda 49 s y en unas dos de cada tres muestras de jstack la JVM está compilando fuentes de kimun que no cambiaron. Después relee y evalúa todas las declaraciones solo para conocer los lectores, aunque ningún archivo haya cambiado.

## Goal

_Describe the concrete result this task must produce._

Con las fuentes sin cambios, el segundo arranque del servicio de un checkout carga clases ya compiladas, y abrir un proyecto sin cambios no evalúa sus declaraciones hasta que algo las necesite.

## Scope

_State what is in scope and what is out of scope._

service-link (orden que lanza el servicio), service (carga) y project-session/workspace (lectores al abrir en :noop). No cambia el release, que ya va compilado, ni el esquema de la base.

## Implementation Path

_Outline the expected implementation route or affected surface._

Guardar las clases como subproducto de la primera carga, en la caché de kimun bajo el build-id y el classpath; publicarlas con un rename al terminar y borrar las viejas. Los lectores se piden cuando un archivo cambia o alguien los usa.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

El segundo arranque sin cambios carga clases compiladas; cambiar una fuente las invalida; dos arranques a la vez o uno cortado no dejan clases a medias; abrir en :noop no evalúa declaraciones y las respuestas son las mismas; tiempos antes y después medidos.
