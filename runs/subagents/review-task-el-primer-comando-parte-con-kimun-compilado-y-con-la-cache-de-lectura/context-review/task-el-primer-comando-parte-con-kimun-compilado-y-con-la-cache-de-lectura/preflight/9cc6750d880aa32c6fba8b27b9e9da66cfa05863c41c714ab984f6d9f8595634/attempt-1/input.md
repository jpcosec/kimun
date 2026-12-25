FILE:desk/tasks/task-el-primer-comando-parte-con-kimun-compilado-y-con-la-cache-de-lectura.md
---
sldb:
  by: agent
  at: '2026-12-24T23:59:51Z'
  authority: generated
  via: create_document
id: task-el-primer-comando-parte-con-kimun-compilado-y-con-la-cache-de-lectura
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/08-distribucion.md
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

# El primer comando parte con kimun compilado y con la caché de lectura

## Rationale

_Explain why this task exists or the business driver behind it._

Con el servicio apagado, el primer comando tarda unos 17 s en este repo. Medido el 2026-12-24 sobre 512db252: 8,5 s son compilar kimun desde fuentes, porque el jar del servicio no lleva sus clases, y 3,8 s son volver a leer cada documento, porque la caché de lectura solo se escribe si el proyecto ya tiene .kimun/.

## Goal

_Describe the concrete result this task must produce._

El paquete instalado responde su primer comando en menos de la mitad del tiempo de hoy en un proyecto que ya se abrió antes.

## Scope

_State what is in scope and what is out of scope._

Dentro: scripts/release.clj (compilar kimun dentro del jar del servicio) y components/source-reading/src/kimun/source_reading/cache.cljc (dónde se guarda la caché de lectura), con sus tests y docs/v2/08. Fuera: compilar el checkout de desarrollo, el pod de tree-sitter, la doble evaluación de declaraciones y Datomic.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) write-service-jar! compila todo namespace de los src de projects/service y pone las clases en el jar, más nuevas que sus fuentes. El build falla si un namespace no compila. 2) La caché de lectura se guarda en .kimun/ si el proyecto la tiene; si no, en el directorio de caché del usuario (XDG_CACHE_HOME o ~/.cache, bajo kimun/), en una carpeta por raíz de proyecto. Nunca se crea .kimun/ en un proyecto que no la tiene. no-disk-write? y KIMUN_NO_READING_CACHE siguen valiendo. Los tests usan un directorio temporal propio. 3) Medir antes y después con el paquete de bb release: primer arranque de todos y arranque con caché, mediana de tres, y tamaño del paquete.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

Un test comprueba que el jar trae las clases de kimun; otro, que un proyecto sin .kimun/ reusa la caché en la segunda apertura y queda sin .kimun/; otro, que un archivo cambiado se vuelve a leer. El arranque con caché del paquete toma menos de la mitad que el de 512db252, medido en la misma máquina, con las cifras en el commit.

FILE:instruccion
Revisión en frío preflight de la tarea task-el-primer-comando-parte-con-kimun-compilado-y-con-la-cache-de-lectura. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
