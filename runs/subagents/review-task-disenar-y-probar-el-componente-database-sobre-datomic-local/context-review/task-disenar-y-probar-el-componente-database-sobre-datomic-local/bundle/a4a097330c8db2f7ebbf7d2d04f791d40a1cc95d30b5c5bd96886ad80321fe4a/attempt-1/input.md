FILE:desk/tasks/task-disenar-y-probar-el-componente-database-sobre-datomic-local.md
---
sldb:
  by: agent
  at: '2026-12-24T14:38:49Z'
  authority: generated
  via: create_document
id: task-disenar-y-probar-el-componente-database-sobre-datomic-local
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
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Diseñar y probar el componente database sobre Datomic Local

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks hasta que el repo sea un Polylith ordenado, protegido por poly. Un componente tiene un nombre que dice qué es; si dan ganas de partir su interface, lo que hay que partir es el componente.

## Goal

_Describe the concrete result this task must produce._

Un diseño corto y una prueba medida que digan cómo database reemplaza a session.engine, query.datalog y la sincronización con Datalevin.

## Scope

_State what is in scope and what is out of scope._

Dentro: un borrador en docs/v2/drafts y una prueba en un directorio temporal. Fuera: tocar código del producto.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer components/{session,query,graph,datalevin} y quién los usa. Probar com.datomic/local en la JVM con las proposiciones reales del repo: cargar, consultar, as-of, reabrir. Escribir docs/v2/drafts/diseno-database-datomic.md: interface de database, esquema, qué se borra, qué pasa con bb, orden de cortes, riesgos y medidas.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

El borrador existe, con el comando y la salida de cada medida.

FILE:instruccion
Cold-bundle de la tarea task-disenar-y-probar-el-componente-database-sobre-datomic-local: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
