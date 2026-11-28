FILE:desk/tasks/task-vistas-como-query-con-jerarquia.md
---
sldb:
  by: agent
  at: '2026-11-28T00:50:31Z'
  authority: generated
  via: create_document
id: task-vistas-como-query-con-jerarquia
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-referencias-comunes-entre-vistas
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Vistas como query con jerarquia

## Rationale

_Explain why this task exists or the business driver behind it._

El grafo de kimun-web se dibuja entero y plano (92 nodos y 250 aristas en el repo) y no se lee. El dueno pidio grafos ordenados con nodos y relaciones tipados libremente y 'vistas de esos nodos o queries sobre esos nodos' (docs/v2/drafts/diseno-vistas-y-grafo.md §1, §3.2 y §3.3).

## Goal

_Describe the concrete result this task must produce._

Una vista es un dato {:focus ref :depth n :direction :out|:in|:both :relations [..] :types [..]} o {:query datalog} o {:hierarchy prefijo}; (view-data spec) devuelve el subgrafo con nodos y aristas tipados, cada nodo con :parent segun la jerarquia por puntos de sus tipos o terminos y cada arista con los ancestros de su relacion; las vistas se pueden declarar en kimun/*.clj con (def-view nombre "doc" spec) y listar con (views).

## Scope

_State what is in scope and what is out of scope._

Dentro: src/kimun/engine o src/kimun/plugins (un namespace nuevo kimun.plugins.views), src/kimun/kernel/types.cljc solo para ancestros de nombres de relacion si falta, la lectura de declaraciones en src/kimun/surface/declare.cljc y kimun.kernel.db/repl para def-view, src/kimun/plugins/sexpr_sdk.cljc, tests nuevos en test/kimun/plugins/views_test.cljc, prototypes/kimun-web/bridge/server.py (POST /api/view {spec}, GET /api/views) y su test. Fuera: notaciones (otra tarea) y UI.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) view-data: foco -> vecindad sobre graph-db/db->graph con kimun.graph.traversal (profundidad y direccion), filtrando por relaciones y tipos; query -> ejecutar el Datalog del kernel y tomar los IDs devueltos como nodos mas las aristas entre ellos; hierarchy -> todos los terminos y tipos cuyo nombre empieza con el prefijo. 2) Salida JSON-friendly: {:spec .. :nodes [{:id ref :kind :label :types [..] :parent ref-o-nil :origin}] :edges [{:id prop-id :source :target :relation :relation-ancestors [..] :context}] :groups [{:id :label :parent}] :truncated bool}; :parent sale de los ancestros por puntos (types/ancestors-of) del termino o del primer tipo enlazado; los grupos intermedios que no existen como nodos se crean como grupos. 3) Limite por defecto 200 nodos con :truncated. 4) def-view: forma declarable, valida el spec, queda en la BD (:views) con su doc y contexto; (views) las lista; resolve-ref de view: usa esto. 5) SDK y sdk-catalog. 6) Bridge: POST /api/view con {spec} o {view: nombre}; GET /api/views.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.surface.declare-test) (let [r (t/run-tests 'kimun.surface.declare-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.kernel.repl-test) (let [r (t/run-tests 'kimun.kernel.repl-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

## Done When

_Name the observable condition that makes the task complete._

views_test cubre vecindad con profundidad 1 y 2, filtro por relacion, query Datalog, jerarquia por prefijo, :parent por puntos y def-view declarada en un proyecto temporal; sobre el repo (view-data {:focus "RingZeroNamespace" :depth 1}) devuelve un subgrafo pequeno; el bridge responde /api/view.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-vistas-como-query-con-jerarquia: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

