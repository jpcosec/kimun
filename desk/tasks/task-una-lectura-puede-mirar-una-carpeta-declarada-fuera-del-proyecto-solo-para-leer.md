---
sldb:
  by: agent
  at: '2026-12-30T02:55:32Z'
  authority: generated
  via: create_document
id: task-una-lectura-puede-mirar-una-carpeta-declarada-fuera-del-proyecto-solo-para-leer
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

# Una lectura puede mirar una carpeta declarada fuera del proyecto, solo para leer

## Rationale

_Explain why this task exists or the business driver behind it._

legos guarda el grafo en una carpeta aparte para no escribir en el proyecto de la persona, y necesita leer el código de esa otra carpeta. Comprobado el 2026-12-29 en main: un (reading (files …)) con ruta absoluta o con un enlace hacia afuera calza con 0 archivos y no avisa. Por eso legos escribió su propio control de huellas y retiro de hechos. Pedido y tamaños en /mnt/ssd/coordinacion/kimun/2026-12-29-repl-apos-y-escrituras.md.

## Goal

_Describe the concrete result this task must produce._

Un proyecto declara por nombre una carpeta externa y sus lecturas sacan de ahí hechos con archivo y línea.

## Scope

_State what is in scope and what is out of scope._

Solo lectura. Nada se lee fuera del proyecto sin estar declarado, y lo declarado para leer no autoriza escrituras (:include/external-roots, del journal, queda igual). La carpeta puede no tener git ni kimun/. No entra .git ni .kimun, ni enlaces que salgan de esa carpeta; si tiene git, se respeta lo que ignora. No se copia nada.

## Implementation Path

_Outline the expected implementation route or affected surface._

Declararlo en kimun.include.edn con un nombre; el archivo se nombra con ese nombre y su ruta dentro de la carpeta, para que el hecho no dependa de dónde está en cada equipo. Un solo lugar resuelve ese nombre para la lista de archivos, el lector y las anclas; toda escritura por ese nombre se rechaza. Revisar la comparación con git de las anclas, la señal de cambio del servicio y el cache de lecturas. Una lectura que calza con 0 archivos por salir del proyecto debe decirlo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Pasa el caso mínimo de legos: grafo en /A, código en /B, el hecho trae archivo y línea; editar o borrar el archivo cambia o quita sus hechos sin reabrir; un archivo ilegible queda como error con su nombre y no bota a los demás; escribir ahí falla; sin declarar, no se lee y se avisa; medido con una carpeta de unos 3.100 archivos y 27 MB.
