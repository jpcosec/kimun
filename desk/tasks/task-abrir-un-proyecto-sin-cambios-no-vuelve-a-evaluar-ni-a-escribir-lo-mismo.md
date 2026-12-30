---
sldb:
  by: agent
  at: '2026-12-30T12:44:17Z'
  authority: generated
  via: create_document
id: task-abrir-un-proyecto-sin-cambios-no-vuelve-a-evaluar-ni-a-escribir-lo-mismo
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

# Abrir un proyecto sin cambios no vuelve a evaluar ni a escribir lo mismo

## Rationale

_Explain why this task exists or the business driver behind it._

legos midió (2026-12-30, bb, máquina cargada) 20 a 30 s para abrir un proyecto: 17 s en evaluar declaraciones y 4 a 6 s en escribirlas en el grafo, casi todo paquetes que no cambian de un proyecto a otro. Leer ese resultado de disco tomaría unos 0,3 s. Su suite tarda 84 minutos por esto. Bajo bb, además, cada apertura intenta publicar la base, falla porque necesita la JVM y la siguiente vuelve a reconstruir.

## Goal

_Describe the concrete result this task must produce._

Abrir un proyecto sin cambios en menos de 3 s bajo bb, también en un proceso nuevo; si cambia un archivo, solo se rehace lo suyo y lo que depende de él.

## Scope

_State what is in scope and what is out of scope._

declaration (evaluación), project-session y session (abrir sobre un valor ya armado), graph (el valor de los paquetes). Los hechos, ids, orden y errores son los mismos que evaluando todo. No cambia el servicio residente ni la compilación de su código, que es otra tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

Guardar en disco lo evaluado de cada archivo, con clave por contenido: su texto, el de lo que requiere y la versión de kimun. Lo que lleva funciones (lectores, recetas, proyecciones) se evalúa igual. El grafo de los paquetes se arma una vez y se guarda; session/open ya acepta :hydrated-db y project-session no lo ofrece. Se lee como datos, nunca se evalúa; se escribe con archivo temporal y rename. Una entrada ilegible se ignora y se rehace.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test abre con y sin caché y compara proposiciones, relaciones, vistas, formas y errores; cambiar un archivo, uno requerido, el lock o la versión de kimun invalida lo que corresponde; dos procesos a la vez no dejan entradas a medias; bajo bb no se intenta publicar lo que necesita la JVM; tiempos antes y después con el guion de legos.
