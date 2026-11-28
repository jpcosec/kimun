FILE:desk/tasks/task-notaciones-de-specir-en-kimun.md
---
sldb:
  by: agent
  at: '2026-11-28T00:55:10Z'
  authority: generated
  via: save_document_payload
id: task-notaciones-de-specir-en-kimun
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-vistas-como-query-con-jerarquia
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Notaciones de specIR en kimun

## Rationale

_Explain why this task exists or the business driver behind it._

specIR, sldb y graph_ui ya resolvieron como se dibuja un nodo y una relacion segun su notacion (statechart, uml-class, componentes, actividad, secuencia, despliegue, matriz). El dueno pidio migrarlo con urgencia (docs/v2/drafts/diseno-vistas-y-grafo.md §1, §3.3). El contrato esta en /home/jp/proyectos/SLDB_1/spec2viz/docs/notation-contract.md (§4 glifos, §5 links, §6 marcas, §11 salida).

## Goal

_Describe the concrete result this task must produce._

kimun resuelve una vista (salida de view-data) con una notacion y devuelve el JSON de notation-contract.md §11 (spec, title, diagram_type, notation, level, layout, nodes con glyph/shape/function/label/label_style/keyword/compartments/markers, links con relation/draw/line/source_end/target_end/label/order, fragments, skipped); las ocho notaciones builtin de spec2viz quedan portadas a EDN y se agregan mindmap y hierarchy.

## Scope

_State what is in scope and what is out of scope._

Dentro: resources/kimun/notations/*.edn (nuevas, portadas de /home/jp/proyectos/SLDB_1/spec2viz/spec2viz/notations/*.yml y palettes/default.yml), un namespace kimun.plugins.notation (resolver y gramatica where), carga opcional de notaciones del proyecto en kimun/notations/*.edn, src/kimun/plugins/sexpr_sdk.cljc ((notations), (render-view spec-o-vista notacion)), test/kimun/plugins/notation_test.cljc, prototypes/kimun-web/bridge/server.py (GET /api/notations; POST /api/view acepta notation) y su test. Fuera: el dibujo en la web (otra tarea).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Portar cada YAML a EDN conservando ids, campos y orden de glifos. 2) Gramatica where de §4: has(x), nonempty(x), x = "v", unidos por ' and ', evaluada sobre el mapa aplanado del nodo: {:id :title(label) :kind :types (lista) :type (primer tipo) mas las claves de :semantics}; label con plantilla {campo}. 3) Casar glifo: primero cuyo where se cumple; el ultimo sin where es el defecto; nodo sin glifo es error tipado notation/no-glyph. 4) Casar link por :relation (comparando tambien ancestros por puntos de la relacion); draw nest vuelve contencion (order 0); relacion sin link va a skipped. 5) mindmap: un solo nodo raiz (el foco), glifos rounded-box, links draw line sin flecha, layout {:kind :tree :direction LR}; hierarchy: layout tree TB y los :parent de view-data como contencion (draw nest). 6) Notacion por defecto si no se pide: hierarchy para {:hierarchy ..}, component para el resto. 7) Bridge y cliente renderView(spec, notation). DECISIONES (preflight-1): Las ocho builtin son los ocho YAML de /home/jp/proyectos/SLDB_1/spec2viz/spec2viz/notations/ (activity, component, component-view-matrix, deployment, reflection, statechart, uml-class y uml-sequence); con mindmap y hierarchy son diez. El id canonico es el nombre del archivo. El campo model de los glifos se ignora en kimun (todo nodo es candidato). La gramatica where es solo conjuncion con ' and ', sin parentesis. Un link calza si su relation es igual a la relacion de la arista o a un ancestro; gana el exacto y despues el ancestro mas largo. Cada entrada de skipped es {relation, source, target}. Una notacion del proyecto con el mismo nombre reemplaza a la builtin. render-view recibe como primer argumento un mapa (spec con :focus, :query o :hierarchy) o un string o simbolo (nombre de vista declarada). POST /api/view recibe {spec} o {view} mas notation opcional: con notation devuelve la salida §11 y sin ella view-data. Notacion por defecto: hierarchy si el spec tiene :hierarchy; component si no. Cada nodo de salida lleva id = ref de kimun y doc = ese mismo ref.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.notation-test) (let [r (t/run-tests 'kimun.plugins.notation-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

## Done When

_Name the observable condition that makes the task complete._

notation_test cubre la gramatica where, el orden de glifos, el glifo por defecto, nest, skipped y que la salida de las diez notaciones tiene las claves de §11; un test compara la salida de statechart para un grafo de estados pequeno con la forma esperada; el bridge devuelve /api/notations con diez entradas.

FILE:instruccion
Cold-bundle de la tarea task-notaciones-de-specir-en-kimun: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb lint
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.notation-test) (let [r (t/run-tests 'kimun.plugins.notation-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter /home/jp/bin/memcap 3 bb -e "(require '[clojure.test :as t] 'kimun.plugins.views-test) (let [r (t/run-tests 'kimun.plugins.views-test)] (System/exit (if (pos? (+ (:fail r) (:error r))) 1 0)))"
- KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter flock /tmp/kimun-bb.lock /home/jp/bin/memcap 3 python3 -m pytest -q prototypes/kimun-web/bridge/tests

