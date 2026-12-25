FILE:desk/tasks/task-reabrir-un-proyecto-desde-la-base-cuesta-como-reabrirlo-en-memoria.md
---
sldb:
  by: agent
  at: '2026-12-25T00:42:10Z'
  authority: generated
  via: create_document
id: task-reabrir-un-proyecto-desde-la-base-cuesta-como-reabrirlo-en-memoria
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-database-datomic.md
depends_on:
- task-lo-que-se-transacta-solo-en-la-sesion-no-queda-en-la-base-guardada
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

# Reabrir un proyecto desde la base cuesta como reabrirlo en memoria

## Rationale

_Explain why this task exists or the business driver behind it._

Reabrir con --engine database toma 8 a 9 s y en memoria 2,6 s, contando solo la sesión. Medido el 2026-12-24: 5 s son leer la base con pull por entidad (leyendo datoms son 0,6 s), 2,5 a 3 s son compilar Datomic desde fuentes (compilado, 0,8 s) y otros 4 a 6 s aparecen si el proceso anterior salió sin cerrar la base. Mientras sea así la base no puede ser la opción por defecto.

## Goal

_Describe the concrete result this task must produce._

Reabrir desde la base, con el paquete instalado, cuesta a lo más 1 s más que en memoria con la caché de lectura.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/database (leer la base completa por datoms), components/query/src/kimun/query/stored.cljc, engine.cljc de session, scripts/release.clj (clases de Datomic en el jar), bases/service (cerrar las bases al apagarse) y docs/v2/drafts/diseno-database-datomic.md. Fuera: cambiar la opción por defecto, publicar en segundo plano, y que d-q lea de database.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) database ofrece leer los datoms de una lista de atributos como datos simples, sin conocer el dominio. 2) stored arma el estado desde ahí y se borran sus consultas pull. 3) El jar del servicio lleva compilado lo que Datomic carga al abrir. 4) El servicio cierra sus sesiones al detenerse, al vencer su inactividad y al recibir SIGTERM. 5) Actualizar el diseño con el orden nuevo de cortes y las medidas: abaratar la lectura; base en disco por defecto publicando tras responder; d-q y d-pull sobre database; escrituras con publish!; lectores uno por uno. 6) Medir con el paquete: reabrir en memoria con caché y desde la base, mediana de tres.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

Hidratar desde la base da el mismo db que se publicó (test); stored no usa pull; un test comprueba que detener el servicio cierra la base; y las cifras del paso 6 están en el diseño. Si la diferencia con la memoria pasa de 1 s, se informa con el desglose y no se cambia el criterio.

FILE:instruccion
Revisión en frío preflight de la tarea task-reabrir-un-proyecto-desde-la-base-cuesta-como-reabrirlo-en-memoria. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
