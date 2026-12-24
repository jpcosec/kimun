FILE:desk/tasks/task-database-sobre-datomic-local-reemplaza-a-datalevin-como-almacen-en-disco.md
---
sldb:
  by: agent
  at: '2026-12-24T22:16:04Z'
  authority: generated
  via: create_document
id: task-database-sobre-datomic-local-reemplaza-a-datalevin-como-almacen-en-disco
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-database-datomic.md
depends_on:
- task-bb-test-corre-solo-lo-que-corre-en-babashka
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

# database sobre Datomic Local reemplaza a Datalevin como almacén en disco

## Rationale

_Explain why this task exists or the business driver behind it._

El almacén en disco es un motor propio sobre el pod de Datalevin, con formato compacto y sin historia. El diseño aceptado (docs/v2/drafts/diseno-database-datomic.md) pone el grafo en Datomic Local. Este es su corte 2: entra database y sale Datalevin.

## Goal

_Describe the concrete result this task must produce._

Existe components/database sobre com.datomic/local; un proyecto se guarda y se reabre desde ahí, y components/datalevin, su pod y el almacenamiento compacto ya no existen.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/database con open, close!, publish!, db, with-ops, q y pull según la sección Interface del diseño; el EngineStore persistente de components/session/src/kimun/session/engine.cljc hecho sobre database; project-session (resolve-engine-choice y la apertura tibia); doctor, package-contract y las opciones --datalevin y --compact; versions.edn, bb.edn, release y CI donde nombran el pod de Datalevin. Fuera: el evaluador de query.datalog y el motor en memoria (corte 3: hasta entonces d-q evalúa sobre el mapa hidratado), las escrituras de sesión con publish! (corte 4), los lectores de (:db @state) (corte 5), what-if, load-sources!, ensure-vocab!, eval! y session/repl.cljc.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) components/database: esquema del diseño (anchoring como entidad, publicación en la transacción, sin prop/edn), una base por proyecto y rama, almacén en .kimun/database, y :mem para tests. Error tipado si un string pasa de 4096 caracteres o si otro proceso tiene el almacén. 2) Conversión del db de graph a transacciones y de vuelta, sin pérdida: hidratar lo publicado da el mismo db. 3) EngineStore persistente sobre database: read-watermark, hydrate-db, apply-delta! (una publicación por delta) y list-activities. 4) project-session abre con él; --memory usa la memoria. Un .kimun/datalevin existente se ignora y doctor dice que se puede borrar; no se migra, porque se reconstruye desde los archivos. 5) Borrar components/datalevin, make-datalevin-engine en session y package-contract, compact-dir!, engine_mappings.cljc si solo lo usa su test, --datalevin, --compact y el pod en versions.edn, release y CI. 6) La historia queda como la guarda Datomic por defecto, sin noHistory. 7) Medir en este repo, antes y después: primera apertura, reapertura tras reiniciar el servicio, tras editar un archivo, memoria residente y disco.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test
- bb test-python

## Done When

_Name the observable condition that makes the task complete._

Un test publica, cierra, reabre y obtiene el mismo db; otro cambia un archivo y solo ese archivo se vuelve a leer; otro consulta el estado anterior con db en una publicación previa. rg -i datalevin en components, bases, projects, scripts, bb.edn, versions.edn y .github no da resultados salvo el aviso de doctor. Las medidas del paso 7 están en el diseño. Si reabrir desde disco no es más rápido que hoy, la memoria queda como opción por defecto y se informa.

FILE:instruccion
Revisión en frío preflight de la tarea task-database-sobre-datomic-local-reemplaza-a-datalevin-como-almacen-en-disco. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
