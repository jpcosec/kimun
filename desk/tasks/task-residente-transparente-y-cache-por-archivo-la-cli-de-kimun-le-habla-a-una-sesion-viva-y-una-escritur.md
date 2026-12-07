---
sldb:
  by: agent
  at: '2026-12-07T15:27:04Z'
  authority: generated
  via: create_document
id: task-residente-transparente-y-cache-por-archivo-la-cli-de-kimun-le-habla-a-una-sesion-viva-y-una-escritur
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Residente transparente y cache por archivo: la CLI de kimun le habla a una sesion viva y una escritura reevalua solo el archivo que cambio

## Rationale

_Explain why this task exists or the business driver behind it._

JP 2026-12-07, misma tarea que sldb (sldb 111b40608, task-proceso-residente-...). Medicion en desk sintetico chico (sala/2026-12-02-migracion-kimun/medicion-kimun-2026-12-07.md): kimun residente responde en ms (Board 0,3-1 ms con Datalevin, lectura 6-9 ms), pero en frio la CLI tarda 0,6 s solo en cargar kimun.face.cli.main (Babashka interpreta todo el arbol de namespaces), y declare add / declare-add! tardan 1,1-1,8 s incluso residente porque reevaluan los 17 .clj y releen los 367 archivos con tree-sitter para comprobar que el proyecto sigue leyendo.

## Goal

_Describe the concrete result this task must produce._

(1) La CLI de kimun reenvia el comando a una sesion residente por proyecto (repl/sesion que ya existe) por un socket local, levantandola bajo demanda; (2) la lectura de cada archivo (.clj evaluado, fuente leida con tree-sitter) se guarda por hash de contenido y una escritura reevalua solo el archivo que cambio y lo que depende de el; (3) carga perezosa: cada comando carga solo sus namespaces.

## Scope

_State what is in scope and what is out of scope._

Dentro: cliente delgado + ciclo de vida del residente (una instancia por proyecto, apagado por inactividad, lock), cache por hash para la lectura y la comprobacion de declare add/remove, requires perezosos en la CLI. Fuera: E2-E4 de la migracion; cambiar el modelo de declaraciones.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

En un desk sintetico chico (scripts/deskops_synthetic_desk.py en /dev/shm, nunca un desk real), con residente tibio: declare read, una consulta tipo Board y declare add bajan de 100 ms; en frio bin/kimun --help baja de 0,6 s. Tests puntuales; sin bb test completo para medir.
