FILE:desk/tasks/task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel.md
---
sldb:
  by: agent
  at: '2026-11-30T05:04:30Z'
  authority: generated
  via: create_document
id: task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-sacar-del-kernel-lo-que-no-es-kernel
pills: []
files: []
pointers: []
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-ker.md
---

# Arboles y Anclaje genericos, lo especifico de cada lenguaje sale del kernel

## Rationale

_Explain why this task exists or the business driver behind it._

El spec de sldb (mecanismos/modulos.md) dice que Arboles vale para todo tipo de fuente y que el kernel casi nunca cambia. Hoy kimun.kernel.trees tiene el perfil SLDB-MD de Markdown y los localizadores de Clojure, y kimun.kernel.anchoring llama directo a ellos: agregar un lenguaje toca el kernel. JP lo registro el 2026-11-30 (drawer task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-ker) y despues pidio seguir hasta terminar.

## Goal

_Describe the concrete result this task must produce._

kimun.kernel.trees solo tiene el contrato generico de un lenguaje (como se lee una fuente en partes con direccion y huella) y kimun.kernel.anchoring ancla, comprueba y re-ancla sobre cualquier lenguaje que reciba por argumento; Markdown y Clojure viven en librerias y se registran desde fuera del kernel, sin cambiar el comportamiento de declare anchors, la certeza de Sosten, CLI, MCP, HTTP ni bridge.

## Scope

_State what is in scope and what is out of scope._

Dentro: (1) nuevo kimun.kernel.trees.language: el contrato de un lenguaje como mapa de funciones y su validacion (spec por docstring y una funcion que comprueba que el mapa tiene las claves), sin requerir ninguna libreria. Claves del contrato: :id (keyword), :accepts? (fn [path] bool), :locator (fn [at path locator] -> {:kind kw :locator ...} o lanza el error declare/bad-locator existente), :parts (fn [host text] -> secuencia de partes; cada parte con :locator, :kind, :lines y :hash, la huella como hoy), :find (fn [parts locator] -> partes que calzan) y, opcional, :states (fn [parts-antes parts-ahora objetivo] -> el resultado de estado que hoy da mark-states) cuando el lenguaje necesita candidatos propios. (2) kimun.kernel.anchoring.declared deja de requerir kimun.kernel.trees.clojure-anchors y la parte Markdown de kimun.kernel.anchoring.marks: la funcion publica que hoy recibe host, proposiciones y opts recibe tambien :languages (vector de mapas de lenguaje) en opts y despacha por :accepts?. La maquina de estados generica (anchored, mutated, ambiguous, missing, unknown y sus reasons, archivo no abierto si git no lo reporta) queda en el kernel. (3) Mover a librerias con git mv (src y tests espejo): kimun.kernel.trees.{cst, cst-ast, profile, ast, inline, render, blocks} -> kimun.lib.markdown.{mismos nombres}; kimun.kernel.trees.clojure-anchors -> kimun.lib.clojure.anchors; kimun.kernel.trees.ast-compact -> kimun.lib.analysis.ast-compact; la parte de kimun.kernel.anchoring.marks especifica de Markdown (secciones, bloques, spans, candidatos por titulo) -> kimun.lib.markdown.anchors, dejando en kimun.kernel.anchoring lo generico. (4) Cada libreria expone su mapa de lenguaje (kimun.lib.markdown.anchors/language y kimun.lib.clojure.anchors/language) y un namespace nuevo kimun.lib.languages arma el registro por defecto (def default [markdown clojure]); quienes hoy llaman a declared (lib.declare, lib.typing, ops.sdk, ops.plugins, face.cli y los que aparezcan) pasan :languages kimun.lib.languages/default. (5) check_rings: prefijos kimun.lib.markdown., kimun.lib.clojure. y kimun.lib.languages. con sus externas; kernel.trees y kernel.anchoring siguen sin poder requerir lib. (6) Docs: docs/v2/03-estandares-de-codigo.md §1, la tabla de §3 de docs/v2/drafts/diseno-kernel-en-modulos.md con nota fechada, AGENTS.md y README.md donde nombren estos namespaces, y anclas de kimun/*.clj. Fuera: unificar los dos caminos de Markdown (parser propio y tree-sitter); lenguajes nuevos; kimun.legacy por dentro (solo actualizar sus requires).

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree /home/jp/proyectos/kimun-kernel2 y rama feat/kernel-fuera, despues de integrada task-sacar-del-kernel-lo-que-no-es-kernel y con la rama rebasada sobre main. Orden: primero el contrato y el despacho con Markdown y Clojure todavia en su lugar, con la suite verde; despues los movimientos; despues check_rings, docs y anclas. DECISIONES: (a) la forma de las respuestas de declare anchors, de certainty y de consequences no cambia: se compara antes y despues sobre este repo (bin/kimun declare anchors y las ops del SDK) y las salidas deben ser identicas byte a byte. (b) Si una ruta no la acepta ningun lenguaje, se comporta como hoy un archivo que no es Markdown ni Clojure (ancla de archivo entero, o :unsupported con reason para localizadores internos). (c) Un cruce que las reglas prohiben no va a pending-crossings: se resuelve pasando el lenguaje por argumento. (d) Comandos: todo bb y bin/kimun como flock /tmp/kimun-bb.lock env KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb ...; playwright sin flock. (e) Evidencia en runs/subagents/2026-11-30-task-arboles-y-anclaje-genericos/; REPORT.md lo escribe el coordinador.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; salida identica a la de antes)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

kimun.kernel.trees solo contiene language; kimun.kernel.anchoring no requiere ningun namespace de Markdown ni de Clojure; Markdown y Clojure se registran desde kimun.lib.languages; las salidas de declare anchors y certainty son identicas antes y despues; bb lint pasa sin entradas nuevas en pending-crossings; suite e invariantes verdes; evidencia en runs/subagents/2026-11-30-task-arboles-y-anclaje-genericos/.

FILE:instruccion
Cold-bundle de la tarea task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check (ok)
- bin/kimun declare anchors (0 rotas; salida identica a la de antes)
- cd prototypes/kimun-web && python3 -m pytest bridge/tests && npx vitest run && npm run build && npx playwright test (todos pasan)

