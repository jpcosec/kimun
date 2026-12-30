---
sldb:
  by: agent
  at: '2026-12-30T20:51:35Z'
  authority: generated
  via: save_document_payload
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

Reiniciar el servicio residente sobre un proyecto sin cambios, con la base al día, toma pocos segundos hasta la primera respuesta.

## Scope

_State what is in scope and what is out of scope._

Perfilar el reinicio por fase y corregir lo que domine en abrir el proyecto. Compilar el código del checkout es la tarea del servicio que no recompila. No se hace una caché para bb.

## Implementation Path

_Outline the expected implementation route or affected surface._

Primero perfilar por fase, en CPU, el reinicio con la base guardada: lo medido hasta ahora dice que domina cargar el grafo guardado (25 a 38 s con 9.000 proposiciones y la máquina cargada). Dos pistas de legos en bb: sources.edn se abre 60 veces al abrir un proyecto (load-default-prefixes en name-resolution/resolve.cljc, y gate.cljc) y abrir cuesta unos 0,34 ms de CPU por hecho, lineal; caso mínimo sintetico.py en runs/medidas/2026-12-30-abrir/ de la rama documento de legos.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test abre con y sin caché y compara proposiciones, relaciones, vistas, formas y errores; cambiar un archivo, uno requerido, el lock o la versión de kimun invalida lo que corresponde; dos procesos a la vez no dejan entradas a medias; bajo bb no se intenta publicar lo que necesita la JVM; tiempos antes y después con el guion de legos.
