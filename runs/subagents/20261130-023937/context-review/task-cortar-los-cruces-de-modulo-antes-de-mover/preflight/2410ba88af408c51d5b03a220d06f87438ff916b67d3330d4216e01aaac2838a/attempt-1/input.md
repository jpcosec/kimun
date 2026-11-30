FILE:desk/tasks/task-cortar-los-cruces-de-modulo-antes-de-mover.md
---
sldb:
  by: agent
  at: '2026-11-30T02:39:14Z'
  authority: generated
  via: create_document
id: task-cortar-los-cruces-de-modulo-antes-de-mover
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
task_type: task.refactor
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-kernel-en-ocho-modulos-y-retiro-del-store-viejo.md
---

# Cortar los cruces de modulo antes de mover

## Rationale

_Explain why this task exists or the business driver behind it._

docs/v2/drafts/diseno-kernel-en-modulos.md §1 lista seis dependencias que cruzan los modulos del spec de sldb (mecanismos/modulos.md) dentro de lo que ira al kernel, mas plugins.authoring que mezcla Proyeccion con decidir. Si se cortan antes, el renombre de la tarea siguiente es mecanico.

## Goal

_Describe the concrete result this task must produce._

Los seis cruces de §1 no existen y authoring queda partido, sin mover ni renombrar archivos y sin cambiar el comportamiento de CLI, MCP, HTTP ni bridge.

## Scope

_State what is in scope and what is out of scope._

Dentro: (1) host.datalevin deja de requerir kernel.datalog: la traduccion (kimun-schema, db->tx-data) vive en kernel.datalog y el puerto recibe esquema y tx-data ya traducidos; (2) kernel.db deja de requerir kernel.datalog: datalog-q y pull pasan a kernel.datalog (o a un namespace de consulta) y los llamadores se actualizan; (3) plugins.views deja de requerir plugins.support: view-data devuelve lo mismo pero la anotacion de certeza (:certainty, zona) la agrega la operacion en plugins.sexpr-sdk; (4) plugins.graph-db deja de requerir graph.store y surface.declared-anchors: canonical se lleva a graph-db y endpoint-ref a kernel.ref (o se invierte la delegacion: declared-anchors usa kernel.ref); (5) surface.declared-anchors deja de requerir surface.models.capture: aligned-spans pasa a un namespace de arbol (surface.markdown.anchors o surface.markdown.ast) y capture lo reexporta si hace falta; (6) surface.markdown.ast y surface.parse-contract dejan de requerir host.store-cache: parser-version pasa a host.treesitter; (7) plugins.sexpr-sdk deja de requerir surface.store-io: seen-baseline lee .kimun/seen.edn por host.seen; (8) plugins.authoring se parte: la escritura sobre la version vista (content-hash, expected-hash, merge3 con :base, escribir el archivo) queda en un namespace nuevo kimun.plugins.write-seen sin requerir surface.declare; lo que comprueba declaraciones (check-declarations!, read-project) queda en plugins.authoring y llama al nuevo. Fuera: mover o renombrar namespaces, tocar kimun.legacy (no existe aun), cambiar nombres de CLI o MCP.

## Implementation Path

_Outline the expected implementation route or affected surface._

Un worktree /home/jp/proyectos/kimun-kernel en la rama feat/kernel-modulos. Un corte por cruce, con su prueba dirigida. Despues de cada corte, grep del require eliminado debe dar vacio en el namespace de origen. DECISIONES: (a) para (7), si .kimun/seen.edn existe se lee aunque no haya store.edn; las pruebas de seen_test y declare_anchors_test que exigian store.edn se ajustan y el REPORT lo dice; declare anchors (cli/commands/declare) se alinea igual. (b) para (3) la forma de la respuesta de /api/view y de view-data via SDK no cambia: test_bridge.py y las e2e lo prueban. (c) ninguna funcion publica se borra sin mover sus llamadores en el mismo corte.

## Validation

_List the checks required before this task can close._

- flock /tmp/kimun-bb.lock ~/bin/memcap 3 bb test (0 fail, 0 error)
- bb oracle (0 mismatches)
- bin/kimun include check limpio
- cd prototypes/kimun-web && python3 -m pytest bridge/tests (todos pasan)
- cd prototypes/kimun-web && npx vitest run && npm run build && npx playwright test (todos pasan)

## Done When

_Name the observable condition that makes the task complete._

Los ocho puntos del scope estan hechos, cada require eliminado no aparece, la suite completa y los invariantes estan verdes y la evidencia esta en runs/subagents/2026-11-29-task-cortar-los-cruces-de-modulo-antes-de-mover/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-cortar-los-cruces-de-modulo-antes-de-mover: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

