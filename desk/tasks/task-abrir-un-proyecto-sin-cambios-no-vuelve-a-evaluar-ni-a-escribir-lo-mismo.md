---
sldb:
  by: agent
  at: '2027-01-01T22:07:59Z'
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

Medido el 2026-12-31 por el servicio, con la base guardada y al día, 13.822 proposiciones y carga 10: 12,5 s hasta la primera respuesta (17 a 32 s con carga 15 a 20). Se reparten en unos 5 s de arrancar la JVM y cargar el código ya compilado, 2 s de cargar las clases de Datomic, 3,5 s de leer el grafo guardado (unos 13 µs por dato, lineal) y 1 a 2 s del resto. El PR 22 deja de leer sources.edn una vez por archivo. Falta: 1. Cargar Datomic en paralelo al arrancar el servicio, no al llegar la primera consulta. 2. Un servicio detenido antes de terminar de escribir la base espera unos 20 s, no la guarda y el reinicio la rehace de los archivos («closed before the database was written»); si se repite, nunca queda guardada: que detenerlo la deje escrita o que lo ya escrito se aproveche. 3. Leer menos del grafo guardado pide otro formato: no se construye sin decidirlo aparte. Medido por legos el 2026-12-31 por el socket, 9.557 proposiciones y 41 paquetes, carga 23 a 38: 40 a 49 s de reloj y 19 a 20 s de CPU al arrancar con la base guardada; sin base útil, 159 s. Su meta es 3 s o un servicio abierto y compartido.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Con la base al día, reiniciar el servicio y responder la primera consulta toma menos de 10 s con 13.800 proposiciones y la máquina con carga menor a 10. Detener el servicio justo después de la primera apertura no obliga a rehacer la base en el reinicio siguiente, con un test que falle antes. La sesión reabierta es igual a una construida de cero: proposiciones, relaciones, vistas, formas y errores.
